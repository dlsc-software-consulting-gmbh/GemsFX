package com.dlsc.gemsfx.skins;

import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;

import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

/**
 * Places context-help annotations and their connector lines on one or more
 * pages. Coordinates, item sizes, and the image bounds are expressed in the
 * same layout coordinate system. Each page contains a subset of the items;
 * pages are used when the placement search cannot accommodate an item alongside
 * the markers already assigned to a page.
 *
 * <p>The algorithm processes items in lane order (top, left, right, bottom),
 * then in anchor order along each lane. A lane is chosen by its distance from
 * the anchor, provided the annotation fits in the space between the image and
 * that layout edge. If no lane fits, the nearest lane is used only for sorting
 * and the placement search is unrestricted.
 *
 * <p>For each item, the algorithm searches every existing page and selects
 * the lowest-scoring placement found. It samples annotation positions rather
 * than searching every possible coordinate, preserves the order of
 * annotations sharing a lane, and rejects overlaps with other annotations,
 * marker handles, and existing lines. It asks {@link ContextHelpLineRouter}
 * for a route with zero, then one, then two bends, stopping at the first bend
 * limit that yields a placement. Scores combine the route's bend, length, and
 * line-intersection costs with twice the annotation's overlap area with the
 * image. A line crossing is penalized rather than forbidden.
 *
 * <p>If a new marker handle intersects an existing route, that route is
 * recalculated before searching for the new annotation. Page changes are
 * committed only for the selected placement. If no existing page works, a new
 * page is tried with the preferred lane, other fitting lanes, and finally an
 * unrestricted search. As a last resort, an annotation is placed at the
 * origin with a simple connector; this fallback does not guarantee that the
 * annotation fits inside the layout or that the connector avoids obstacles.
 * The search is heuristic, so failure to find a placement does not prove that
 * no geometric solution exists.
 */
final class ContextHelpMarkerLayout {

    private static final double GAP = 8;
    private static final double STEP = 24;

    /** An image edge along which annotations can be arranged. */
    enum Lane {
        TOP, LEFT, RIGHT, BOTTOM
    }

    /**
     * Assigns items to pages and computes annotation bounds and connector routes.
     * The input list is not reordered; returned pages and placements are in
     * processing order.
     *
     * @param items markers and measured annotation dimensions to place
     * @param width available layout width
     * @param height available layout height
     * @param imageBounds bounds of the image around which lanes are chosen
     * @return pages of placements; an empty input produces no pages
     */
    static List<List<Placement>> layout(List<Item> items, double width, double height, Bounds imageBounds) {
        List<List<Placement>> pages = new ArrayList<>();
        List<Item> ordered = new ArrayList<>(items);
        // Spatial ordering keeps annotations on an edge in the same order as
        // their anchors and gives the greedy page assignment a stable order.
        ordered.sort(Comparator.comparing((Item item) -> sortLane(item, width, height, imageBounds).ordinal())
                .thenComparingDouble(item -> laneCoordinate(item, sortLane(item, width, height, imageBounds)))
                .thenComparingDouble(item -> item.anchor.getX())
                .thenComparingDouble(item -> item.anchor.getY()));
        for (Item item : ordered) {
            Lane lane = availableLane(item, width, height, imageBounds);
            Placement best = null;
            List<Placement> bestPage = null;
            List<Placement> bestPageRoutes = null;
            for (List<Placement> page : pages) {
                // Rerouting may modify the page; keep those changes tentative
                // until this page is selected as the best candidate.
                List<Placement> candidatePage = new ArrayList<>(page);
                Placement candidate = findPlacement(item, candidatePage, width, height, imageBounds, lane);
                if (candidate != null && (best == null || candidate.score < best.score)) {
                    best = candidate;
                    bestPage = page;
                    bestPageRoutes = candidatePage;
                }
            }
            if (best == null) {
                bestPage = new ArrayList<>();
                pages.add(bestPage);
                best = findPlacement(item, bestPage, width, height, imageBounds, lane);
                if (best == null && lane != null) {
                    // Other lanes and unrestricted placement are tried only on
                    // a new page, after the preferred lane has failed there.
                    for (Lane alternative : Lane.values()) {
                        if (alternative != lane && fitsLane(item, alternative, width, height, imageBounds)) {
                            best = findPlacement(item, bestPage, width, height, imageBounds, alternative);
                            if (best != null) {
                                break;
                            }
                        }
                    }
                    if (best == null) {
                        best = findPlacement(item, bestPage, width, height, imageBounds, null);
                    }
                }
                if (best == null) {
                    // Keep the marker visible even when the heuristic cannot
                    // find a valid placement within the available space.
                    Bounds bounds = new BoundingBox(0, 0, item.width, item.height);
                    Point2D end = nearestCorner(item.anchor, titleBounds(item, bounds));
                    Point2D bend = new Point2D(item.anchor.getX(), end.getY());
                    List<Point2D> route = item.anchor.equals(bend) || bend.equals(end)
                            ? Arrays.asList(item.anchor, end) : Arrays.asList(item.anchor, bend, end);
                    best = new Placement(item, bounds, route, 0, null);
                }
            } else {
                bestPage.clear();
                bestPage.addAll(bestPageRoutes);
            }
            bestPage.add(best);
        }
        return pages;
    }

    /**
     * Tries to place an item on a page, updating the page's routes if needed.
     * Returns {@code null} if handles are too close, rerouting fails, or no
     * placement is found with up to two bends.
     */
    private static Placement findPlacement(Item item, List<Placement> page, double width, double height,
                                           Bounds imageBounds, Lane lane) {
        // Closely spaced handles cannot coexist on this page regardless of
        // where their annotations are placed.
        for (Placement other : page) {
            double minX = (item.view.prefWidth(-1) + other.item.view.prefWidth(-1)) / 2 + GAP;
            double minY = (item.view.prefHeight(-1) + other.item.view.prefHeight(-1)) / 2 + GAP;
            if (Math.abs(item.anchor.getX() - other.item.anchor.getX()) < minX
                    && Math.abs(item.anchor.getY() - other.item.anchor.getY()) < minY) {
                return null;
            }
        }
        Bounds newHandle = handleBounds(item);
        for (int i = 0; i < page.size(); i++) {
            Placement existing = page.get(i);
            if (!intersectsLine(newHandle, existing.route)) {
                continue;
            }
            // Protect the new handle by rerouting any existing connector that
            // crosses it, while avoiding the remaining annotations and handles.
            List<Bounds> obstacles = new ArrayList<>();
            List<List<Point2D>> lines = new ArrayList<>();
            obstacles.add(newHandle);
            addAnnotationObstacles(obstacles, existing.item, existing.bounds);
            for (Placement other : page) {
                if (other != existing) {
                    obstacles.add(other.bounds);
                    obstacles.add(handleBounds(other.item));
                    lines.add(other.route);
                }
            }
            List<Point2D> route = ContextHelpLineRouter.route(existing.item.anchor, titleBounds(existing.item, existing.bounds), obstacles,
                    lines, width, height, 2);
            if (route == null) {
                return null;
            }
            page.set(i, new Placement(existing.item, existing.bounds, route, existing.score, existing.lane));
        }
        // Prefer a placement found with a lower bend limit before considering
        // positions that need more complex connectors.
        for (int bends = 0; bends <= 2; bends++) {
            Placement placement = findPlacement(item, page, width, height, imageBounds, lane, bends);
            if (placement != null) {
                return placement;
            }
        }
        return null;
    }

    /**
     * Samples candidate annotation positions for one bend limit and returns
     * the lowest-scoring valid placement, or {@code null} if none is found.
     * A non-null lane fixes the coordinate perpendicular to the image edge.
     */
    private static Placement findPlacement(Item item, List<Placement> page, double width, double height,
                                           Bounds imageBounds, Lane lane, int maxBends) {
        List<Bounds> obstacles = new ArrayList<>();
        List<List<Point2D>> existingLines = new ArrayList<>();
        for (Placement other : page) {
            obstacles.add(other.bounds);
            obstacles.add(handleBounds(other.item));
            existingLines.add(other.route);
        }
        double maxX = Math.max(0, width - item.width);
        double maxY = Math.max(0, height - item.height);
        Placement best = null;
        List<Double> xs = positions(maxX, item.anchor.getX(), item.titleWidth, item.strokeInset);
        List<Double> ys = positions(maxY, item.anchor.getY(), item.titleHeight, item.strokeInset);
        double inset = handlePadding(item) + GAP;
        // Fix one axis for a lane; otherwise search the full sampled grid.
        if (lane == Lane.LEFT) {
            xs = Arrays.asList(Math.max(0, imageBounds.getMinX() - item.width - inset));
        } else if (lane == Lane.RIGHT) {
            xs = Arrays.asList(Math.min(maxX, imageBounds.getMaxX() + inset));
        } else if (lane == Lane.TOP) {
            ys = Arrays.asList(Math.max(0, imageBounds.getMinY() - item.height - inset));
        } else if (lane == Lane.BOTTOM) {
            ys = Arrays.asList(Math.min(maxY, imageBounds.getMaxY() + inset));
        }
        for (double y : ys) {
            for (double x : xs) {
                Bounds bounds = new BoundingBox(x, y, item.width, item.height);
                if (contains(bounds, item.anchor, handlePadding(item))) {
                    continue;
                }
                // Reject collisions and reversed lane ordering before paying
                // the cost of routing a connector for this position.
                boolean overlaps = false;
                for (Placement other : page) {
                    if (outOfLaneOrder(item, bounds, lane, other)
                            || intersects(bounds, other.bounds, GAP)
                            || contains(bounds, other.item.anchor, handlePadding(other.item))
                            || contains(other.bounds, item.anchor, handlePadding(item))
                            || intersectsLine(bounds, other.route)) {
                        overlaps = true;
                        break;
                    }
                }
                if (overlaps) {
                    continue;
                }
                List<Bounds> routeObstacles = new ArrayList<>(obstacles);
                // The connector may follow the title edge, but must avoid the
                // rest of its own annotation as well as other page elements.
                addAnnotationObstacles(routeObstacles, item, bounds);
                List<Point2D> route = ContextHelpLineRouter.route(item.anchor, titleBounds(item, bounds), routeObstacles,
                        existingLines, width, height, maxBends);
                if (route == null) {
                    continue;
                }
                double score = routeScore(route, existingLines) + intersectionArea(bounds, imageBounds) * 2;
                if (best == null || score < best.score) {
                    best = new Placement(item, bounds, route, score, lane);
                }
            }
        }
        return best;
    }

    /**
     * Builds sorted, deduplicated grid positions plus anchor-relative positions.
     * The latter allow useful title alignments that a coarse grid might miss.
     */
    private static List<Double> positions(double max, double anchor, double titleSize, double strokeInset) {
        TreeSet<Double> positions = new TreeSet<>();
        double step = Math.max(STEP, max / 36);
        int count = (int) Math.ceil(max / step);
        for (int i = 0; i <= count; i++) {
            positions.add(Math.min(i * step, max));
        }
        positions.add(Math.max(0, Math.min(max, anchor)));
        positions.add(Math.max(0, Math.min(max, anchor - strokeInset)));
        positions.add(Math.max(0, Math.min(max, anchor - titleSize / 2)));
        positions.add(Math.max(0, Math.min(max, anchor - titleSize)));
        positions.add(Math.max(0, Math.min(max, anchor - titleSize + strokeInset)));
        return new ArrayList<>(positions);
    }

    /** Returns the closest image edge, whether or not its lane has room. */
    private static Lane nearestLane(Item item, Bounds image) {
        Lane best = Lane.TOP;
        double distance = laneDistance(item, best, image);
        for (Lane lane : Lane.values()) {
            double candidate = laneDistance(item, lane, image);
            if (candidate < distance) {
                best = lane;
                distance = candidate;
            }
        }
        return best;
    }

    /** Returns the closest lane with enough perpendicular space, or {@code null}. */
    private static Lane availableLane(Item item, double width, double height, Bounds image) {
        Lane best = null;
        double distance = Double.POSITIVE_INFINITY;
        for (Lane lane : Lane.values()) {
            double candidate = laneDistance(item, lane, image);
            if (fitsLane(item, lane, width, height, image) && candidate < distance) {
                best = lane;
                distance = candidate;
            }
        }
        return best;
    }

    /** Uses a nearest edge for ordering even when placement has no usable lane. */
    private static Lane sortLane(Item item, double width, double height, Bounds image) {
        Lane lane = availableLane(item, width, height, image);
        return lane != null ? lane : nearestLane(item, image);
    }

    /** Prevents annotations on the same lane from reversing their anchor order. */
    private static boolean outOfLaneOrder(Item item, Bounds bounds, Lane lane, Placement other) {
        if (lane == null || lane != other.lane) {
            return false;
        }
        double itemPosition = laneCoordinate(item, lane);
        double otherPosition = laneCoordinate(other.item, lane);
        if (lane == Lane.TOP || lane == Lane.BOTTOM) {
            return itemPosition >= otherPosition ? bounds.getMinX() < other.bounds.getMaxX() + GAP
                    : bounds.getMaxX() + GAP > other.bounds.getMinX();
        }
        return itemPosition >= otherPosition ? bounds.getMinY() < other.bounds.getMaxY() + GAP
                : bounds.getMaxY() + GAP > other.bounds.getMinY();
    }

    /** Checks whether the annotation fits between an image edge and layout edge. */
    private static boolean fitsLane(Item item, Lane lane, double width, double height, Bounds image) {
        switch (lane) {
            case TOP:
                return image.getMinY() >= item.height;
            case BOTTOM:
                return height - image.getMaxY() >= item.height;
            case LEFT:
                return image.getMinX() >= item.width;
            case RIGHT:
                return width - image.getMaxX() >= item.width;
            default:
                throw new AssertionError(lane);
        }
    }

    /** Measures perpendicular distance from the anchor to an image edge. */
    private static double laneDistance(Item item, Lane lane, Bounds image) {
        switch (lane) {
            case TOP:
                return Math.abs(item.anchor.getY() - image.getMinY());
            case BOTTOM:
                return Math.abs(item.anchor.getY() - image.getMaxY());
            case LEFT:
                return Math.abs(item.anchor.getX() - image.getMinX());
            case RIGHT:
                return Math.abs(item.anchor.getX() - image.getMaxX());
            default:
                throw new AssertionError(lane);
        }
    }

    /** Returns the anchor coordinate parallel to the specified lane. */
    private static double laneCoordinate(Item item, Lane lane) {
        return lane == Lane.TOP || lane == Lane.BOTTOM ? item.anchor.getX() : item.anchor.getY();
    }

    /** Computes a conservative handle radius with extra separation. */
    private static double handlePadding(Item item) {
        return Math.max(item.view.prefWidth(-1), item.view.prefHeight(-1)) / 2 + GAP;
    }

    /** Encloses the padded marker handle in a square routing obstacle. */
    private static Bounds handleBounds(Item item) {
        double radius = handlePadding(item);
        return new BoundingBox(item.anchor.getX() - radius, item.anchor.getY() - radius,
                radius * 2, radius * 2);
    }

    /** Insets the title's bounds to account for its stroke when routing. */
    private static Bounds titleBounds(Item item, Bounds bounds) {
        double xInset = Math.min(item.strokeInset, item.titleWidth / 4);
        double yInset = Math.min(item.strokeInset, item.titleHeight / 4);
        return new BoundingBox(bounds.getMinX() + xInset, bounds.getMinY() + yInset,
                item.titleWidth - xInset * 2, item.titleHeight - yInset * 2);
    }

    /**
     * Adds the annotation body below and to the right of the title as routing
     * obstacles. Insets leave room for border strokes and edge-following lines.
     */
    private static void addAnnotationObstacles(List<Bounds> obstacles, Item item, Bounds bounds) {
        double inset = item.strokeInset + .5;
        double belowHeight = bounds.getHeight() - item.titleHeight;
        if (belowHeight > inset * 2 && bounds.getWidth() > inset * 2) {
            obstacles.add(new BoundingBox(bounds.getMinX() + inset, bounds.getMinY() + item.titleHeight + inset,
                    bounds.getWidth() - inset * 2, belowHeight - inset * 2));
        }
        double rightWidth = bounds.getWidth() - item.titleWidth;
        if (rightWidth > inset * 2 && item.titleHeight > inset * 2) {
            obstacles.add(new BoundingBox(bounds.getMinX() + item.titleWidth + inset, bounds.getMinY() + inset,
                    rightWidth - inset * 2, item.titleHeight - inset * 2));
        }
    }

    /** Selects a corner for the last-resort connector. */
    private static Point2D nearestCorner(Point2D point, Bounds bounds) {
        double x = point.getX() < bounds.getCenterX() ? bounds.getMinX() : bounds.getMaxX();
        double y = point.getY() < bounds.getCenterY() ? bounds.getMinY() : bounds.getMaxY();
        return new Point2D(x, y);
    }

    /** Tests whether a point lies in the bounds expanded by the given gap. */
    private static boolean contains(Bounds bounds, Point2D point, double gap) {
        return point.getX() >= bounds.getMinX() - gap && point.getX() <= bounds.getMaxX() + gap
                && point.getY() >= bounds.getMinY() - gap && point.getY() <= bounds.getMaxY() + gap;
    }

    /** Tests whether two bounds overlap after applying the requested gap. */
    private static boolean intersects(Bounds a, Bounds b, double gap) {
        return a.getMinX() < b.getMaxX() + gap && a.getMaxX() + gap > b.getMinX()
                && a.getMinY() < b.getMaxY() + gap && a.getMaxY() + gap > b.getMinY();
    }

    /** Checks whether any segment of a route intersects the bounds. */
    private static boolean intersectsLine(Bounds bounds, List<Point2D> route) {
        Rectangle2D rectangle = new Rectangle2D.Double(bounds.getMinX(), bounds.getMinY(),
                bounds.getWidth(), bounds.getHeight());
        for (int i = 1; i < route.size(); i++) {
            Point2D start = route.get(i - 1);
            Point2D end = route.get(i);
            if (rectangle.intersectsLine(start.getX(), start.getY(), end.getX(), end.getY())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Scores a route with the router's weights: 10,000 per bend, its length,
     * and 1,000 per intersecting segment pair with existing lines.
     */
    private static double routeScore(List<Point2D> route, List<List<Point2D>> existingLines) {
        double score = (route.size() - 2) * 10000;
        for (int i = 1; i < route.size(); i++) {
            Point2D a = route.get(i - 1);
            Point2D b = route.get(i);
            score += a.distance(b);
            for (List<Point2D> existing : existingLines) {
                for (int j = 1; j < existing.size(); j++) {
                    Point2D c = existing.get(j - 1);
                    Point2D d = existing.get(j);
                    if (Line2D.linesIntersect(a.getX(), a.getY(), b.getX(), b.getY(),
                            c.getX(), c.getY(), d.getX(), d.getY())) {
                        score += 1000;
                    }
                }
            }
        }
        return score;
    }

    /** Returns the area shared by two bounds, or zero when they do not overlap. */
    private static double intersectionArea(Bounds a, Bounds b) {
        double width = Math.max(0, Math.min(a.getMaxX(), b.getMaxX()) - Math.max(a.getMinX(), b.getMinX()));
        double height = Math.max(0, Math.min(a.getMaxY(), b.getMaxY()) - Math.max(a.getMinY(), b.getMinY()));
        return width * height;
    }

    /** Input geometry and marker view for one annotation. */
    static final class Item {
        final ContextHelpViewSkin.MarkerView view;
        final Point2D anchor;
        final double width;
        final double height;
        final double titleWidth;
        final double titleHeight;
        final double strokeInset;

        Item(ContextHelpViewSkin.MarkerView view, Point2D anchor, double width, double height) {
            this(view, anchor, width, height, width, height, 0);
        }

        Item(ContextHelpViewSkin.MarkerView view, Point2D anchor, double width, double height,
             double titleWidth, double titleHeight, double strokeInset) {
            this.view = view;
            this.anchor = anchor;
            this.width = width;
            this.height = height;
            this.titleWidth = titleWidth;
            this.titleHeight = titleHeight;
            this.strokeInset = strokeInset;
        }
    }

    /** An item's annotation bounds, connector, score, and selected lane. */
    static final class Placement {
        final Item item;
        final Bounds bounds;
        final List<Point2D> route;
        final double score;
        final Lane lane;

        Placement(Item item, Bounds bounds, List<Point2D> route, double score, Lane lane) {
            this.item = item;
            this.bounds = bounds;
            this.route = route;
            this.score = score;
            this.lane = lane;
        }
    }
}
