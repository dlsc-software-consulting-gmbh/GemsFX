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

final class ContextHelpMarkerLayout {

    private static final double GAP = 8;
    private static final double STEP = 24;

    enum Lane {
        TOP, LEFT, RIGHT, BOTTOM
    }

    static List<List<Placement>> layout(List<Item> items, double width, double height, Bounds imageBounds) {
        List<List<Placement>> pages = new ArrayList<>();
        List<Item> ordered = new ArrayList<>(items);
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

    private static Placement findPlacement(Item item, List<Placement> page, double width, double height,
                                           Bounds imageBounds, Lane lane) {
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
        for (int bends = 0; bends <= 2; bends++) {
            Placement placement = findPlacement(item, page, width, height, imageBounds, lane, bends);
            if (placement != null) {
                return placement;
            }
        }
        return null;
    }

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

    private static Lane sortLane(Item item, double width, double height, Bounds image) {
        Lane lane = availableLane(item, width, height, image);
        return lane != null ? lane : nearestLane(item, image);
    }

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

    private static double laneCoordinate(Item item, Lane lane) {
        return lane == Lane.TOP || lane == Lane.BOTTOM ? item.anchor.getX() : item.anchor.getY();
    }

    private static double handlePadding(Item item) {
        return Math.max(item.view.prefWidth(-1), item.view.prefHeight(-1)) / 2 + GAP;
    }

    private static Bounds handleBounds(Item item) {
        double radius = handlePadding(item);
        return new BoundingBox(item.anchor.getX() - radius, item.anchor.getY() - radius,
                radius * 2, radius * 2);
    }

    private static Bounds titleBounds(Item item, Bounds bounds) {
        double xInset = Math.min(item.strokeInset, item.titleWidth / 4);
        double yInset = Math.min(item.strokeInset, item.titleHeight / 4);
        return new BoundingBox(bounds.getMinX() + xInset, bounds.getMinY() + yInset,
                item.titleWidth - xInset * 2, item.titleHeight - yInset * 2);
    }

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

    private static Point2D nearestCorner(Point2D point, Bounds bounds) {
        double x = point.getX() < bounds.getCenterX() ? bounds.getMinX() : bounds.getMaxX();
        double y = point.getY() < bounds.getCenterY() ? bounds.getMinY() : bounds.getMaxY();
        return new Point2D(x, y);
    }

    private static boolean contains(Bounds bounds, Point2D point, double gap) {
        return point.getX() >= bounds.getMinX() - gap && point.getX() <= bounds.getMaxX() + gap
                && point.getY() >= bounds.getMinY() - gap && point.getY() <= bounds.getMaxY() + gap;
    }

    private static boolean intersects(Bounds a, Bounds b, double gap) {
        return a.getMinX() < b.getMaxX() + gap && a.getMaxX() + gap > b.getMinX()
                && a.getMinY() < b.getMaxY() + gap && a.getMaxY() + gap > b.getMinY();
    }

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

    private static double intersectionArea(Bounds a, Bounds b) {
        double width = Math.max(0, Math.min(a.getMaxX(), b.getMaxX()) - Math.max(a.getMinX(), b.getMinX()));
        double height = Math.max(0, Math.min(a.getMaxY(), b.getMaxY()) - Math.max(a.getMinY(), b.getMinY()));
        return width * height;
    }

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
