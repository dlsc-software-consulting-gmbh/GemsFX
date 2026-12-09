package com.dlsc.gemsfx.skins;

import javafx.geometry.Bounds;
import javafx.geometry.Point2D;

import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Finds an orthogonal connector from a marker anchor to a corner of a help
 * annotation's title. All coordinates, bounds, and dimensions must use the
 * same layout coordinate system.
 *
 * <p>This is a bounded candidate search, not a general-purpose pathfinder. For
 * each of the target's four corners it considers a straight line, the two
 * possible one-bend lines, and two-bend lines through selected horizontal or
 * vertical corridors. The corridors are the layout edges and, when two bends
 * are allowed, positions {@value #CLEARANCE} units outside each obstacle,
 * clamped to the layout dimensions. Consequently, even if a route exists, it
 * may not be among the candidates; allowing more than two bends does not add
 * candidates with more bends.
 *
 * <p>Each candidate is simplified before the bend limit and intersection
 * checks are applied. A candidate is rejected if it crosses an obstacle or
 * the inset target interior, or if its length exceeds twice the Manhattan
 * distance to its chosen corner plus {@value #MAX_DETOUR} units. The target
 * inset permits a connector to meet or follow its border. Among the remaining
 * candidates, the router minimizes a weighted score: 10,000 per bend, the
 * total length, and 1,000 per intersecting pair of segments with existing
 * lines. Existing lines are therefore a soft preference, not obstacles, and
 * the weights do not guarantee that fewer bends or crossings always win.
 * Ties retain the first candidate encountered.
 */
final class ContextHelpLineRouter {

    private static final double CLEARANCE = 8;
    private static final double MAX_DETOUR = 100;

    private ContextHelpLineRouter() {
    }

    /**
     * Finds a route without considering previously drawn lines.
     *
     * @param start     the marker anchor
     * @param target    the title bounds, whose corners are possible endpoints
     * @param obstacles bounds that the connector must not intersect
     * @param width     the layout width used to define and clamp corridors
     * @param height    the layout height used to define and clamp corridors
     * @param maxBends  the maximum number of bends in the simplified route
     * @return the ordered route points, including start and target corner, or
     * {@code null} if no generated candidate is acceptable
     */
    static List<Point2D> route(Point2D start, Bounds target, List<Bounds> obstacles,
                               double width, double height, int maxBends) {
        return route(start, target, obstacles, Collections.emptyList(), width, height, maxBends);
    }

    /**
     * Finds the lowest-scoring acceptable route while discouraging intersections
     * with previously drawn polylines. Each pair of intersecting segments adds
     * to the score, including segments that touch or overlap.
     *
     * @param start         the marker anchor
     * @param target        the title bounds, whose corners are possible endpoints
     * @param obstacles     bounds that the connector must not intersect
     * @param existingLines polylines to consider when scoring intersections
     * @param width         the layout width used to define and clamp corridors
     * @param height        the layout height used to define and clamp corridors
     * @param maxBends      the maximum number of bends in the simplified route
     * @return the ordered route points, including start and target corner, or
     * {@code null} if no generated candidate is acceptable
     */
    static List<Point2D> route(Point2D start, Bounds target, List<Bounds> obstacles,
                               List<List<Point2D>> existingLines, double width, double height, int maxBends) {
        // Ending at a corner lets the last segment approach along a title edge.
        List<Point2D> ends = Arrays.asList(
                new Point2D(target.getMinX(), target.getMinY()),
                new Point2D(target.getMaxX(), target.getMinY()),
                new Point2D(target.getMinX(), target.getMaxY()),
                new Point2D(target.getMaxX(), target.getMaxY()));
        List<Double> xs = new ArrayList<>(Arrays.asList(0d, width));
        List<Double> ys = new ArrayList<>(Arrays.asList(0d, height));
        if (maxBends >= 2) {
            // Obstacle offsets provide corridors that can go around their edges;
            // layout edges also provide detours when no obstacle offset works.
            for (Bounds obstacle : obstacles) {
                xs.add(clamp(obstacle.getMinX() - CLEARANCE, 0, width));
                xs.add(clamp(obstacle.getMaxX() + CLEARANCE, 0, width));
                ys.add(clamp(obstacle.getMinY() - CLEARANCE, 0, height));
                ys.add(clamp(obstacle.getMaxY() + CLEARANCE, 0, height));
            }
        }

        List<Point2D> best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        for (Point2D end : ends) {
            List<List<Point2D>> candidates = new ArrayList<>();
            // Enumerate straight, L-shaped, and corridor-based routes in that order.
            if (start.getX() == end.getX() || start.getY() == end.getY()) {
                candidates.add(Arrays.asList(start, end));
            }
            if (maxBends >= 1) {
                candidates.add(Arrays.asList(start, new Point2D(start.getX(), end.getY()), end));
                candidates.add(Arrays.asList(start, new Point2D(end.getX(), start.getY()), end));
            }
            if (maxBends >= 2) {
                for (double corridor : xs) {
                    candidates.add(Arrays.asList(start, new Point2D(corridor, start.getY()),
                            new Point2D(corridor, end.getY()), end));
                }
                for (double corridor : ys) {
                    candidates.add(Arrays.asList(start, new Point2D(start.getX(), corridor),
                            new Point2D(end.getX(), corridor), end));
                }
            }
            for (List<Point2D> candidate : candidates) {
                // A corridor can coincide with an endpoint or another segment;
                // count bends and test intersections only after simplifying it.
                List<Point2D> points = simplify(candidate);
                if (points.size() < 2 || points.size() > maxBends + 2
                        || intersectsTargetInterior(points, target) || intersectsAny(points, obstacles)) {
                    continue;
                }
                // Penalize bends and crossings, but keep length in the same score
                // so a sufficiently shorter route can outweigh those penalties.
                double score = (points.size() - 2) * 10000;
                double length = 0;
                for (int i = 1; i < points.size(); i++) {
                    Point2D a = points.get(i - 1);
                    Point2D b = points.get(i);
                    double segmentLength = a.distance(b);
                    length += segmentLength;
                    score += segmentLength;
                    for (List<Point2D> other : existingLines) {
                        for (int j = 1; j < other.size(); j++) {
                            Point2D c = other.get(j - 1);
                            Point2D d = other.get(j);
                            if (Line2D.linesIntersect(a.getX(), a.getY(), b.getX(), b.getY(),
                                    c.getX(), c.getY(), d.getX(), d.getY())) {
                                score += 1000;
                            }
                        }
                    }
                }
                // Avoid extreme detours so the layout can try another placement.
                double directLength = Math.abs(start.getX() - end.getX()) + Math.abs(start.getY() - end.getY());
                if (length > directLength * 2 + MAX_DETOUR) {
                    continue;
                }
                if (score < bestScore) {
                    best = points;
                    bestScore = score;
                }
            }
        }
        return best;
    }

    /**
     * Removes consecutive duplicate points and intermediate collinear points.
     * This also collapses degenerate bends created by coincident corridors.
     */
    private static List<Point2D> simplify(List<Point2D> points) {
        List<Point2D> result = new ArrayList<>();
        for (Point2D point : points) {
            if (!result.isEmpty() && result.get(result.size() - 1).equals(point)) {
                continue;
            }
            while (result.size() >= 2) {
                Point2D a = result.get(result.size() - 2);
                Point2D b = result.get(result.size() - 1);
                if ((a.getX() == b.getX() && b.getX() == point.getX())
                        || (a.getY() == b.getY() && b.getY() == point.getY())) {
                    result.remove(result.size() - 1);
                } else {
                    break;
                }
            }
            result.add(point);
        }
        return result;
    }

    /**
     * Checks an inset rectangle rather than the full target so that contact
     * with the target border is allowed. The inset is capped for small targets.
     */
    private static boolean intersectsTargetInterior(List<Point2D> points, Bounds target) {
        double inset = Math.min(.5, Math.min(target.getWidth(), target.getHeight()) / 4);
        Rectangle2D interior = new Rectangle2D.Double(target.getMinX() + inset, target.getMinY() + inset,
                Math.max(0, target.getWidth() - 2 * inset), Math.max(0, target.getHeight() - 2 * inset));
        return intersects(points, interior);
    }

    /**
     * Checks every segment against every obstacle's rectangular bounds.
     */
    private static boolean intersectsAny(List<Point2D> points, List<Bounds> obstacles) {
        for (Bounds obstacle : obstacles) {
            Rectangle2D rectangle = new Rectangle2D.Double(obstacle.getMinX(), obstacle.getMinY(),
                    obstacle.getWidth(), obstacle.getHeight());
            if (intersects(points, rectangle)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns whether any segment intersects or touches the rectangle.
     */
    private static boolean intersects(List<Point2D> points, Rectangle2D rectangle) {
        for (int i = 1; i < points.size(); i++) {
            Point2D a = points.get(i - 1);
            Point2D b = points.get(i);
            if (rectangle.intersectsLine(a.getX(), a.getY(), b.getX(), b.getY())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Keeps a candidate corridor within the layout's corresponding dimension.
     */
    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(value, maximum));
    }
}
