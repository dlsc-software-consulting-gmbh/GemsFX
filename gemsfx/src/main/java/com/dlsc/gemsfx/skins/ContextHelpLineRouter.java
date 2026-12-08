package com.dlsc.gemsfx.skins;

import javafx.geometry.Bounds;
import javafx.geometry.Point2D;

import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

final class ContextHelpLineRouter {

    private static final double CLEARANCE = 8;
    private static final double MAX_DETOUR = 100;

    private ContextHelpLineRouter() {
    }

    static List<Point2D> route(Point2D start, Bounds target, List<Bounds> obstacles,
                               double width, double height, int maxBends) {
        return route(start, target, obstacles, Collections.emptyList(), width, height, maxBends);
    }

    static List<Point2D> route(Point2D start, Bounds target, List<Bounds> obstacles,
                               List<List<Point2D>> existingLines, double width, double height, int maxBends) {
        List<Point2D> ends = Arrays.asList(
                new Point2D(target.getMinX(), target.getMinY()),
                new Point2D(target.getMaxX(), target.getMinY()),
                new Point2D(target.getMinX(), target.getMaxY()),
                new Point2D(target.getMaxX(), target.getMaxY()));
        List<Double> xs = new ArrayList<>(Arrays.asList(0d, width));
        List<Double> ys = new ArrayList<>(Arrays.asList(0d, height));
        if (maxBends >= 2) {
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
                List<Point2D> points = simplify(candidate);
                if (points.size() < 2 || points.size() > maxBends + 2
                        || intersectsTargetInterior(points, target) || intersectsAny(points, obstacles)) {
                    continue;
                }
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

    private static boolean intersectsTargetInterior(List<Point2D> points, Bounds target) {
        double inset = Math.min(.5, Math.min(target.getWidth(), target.getHeight()) / 4);
        Rectangle2D interior = new Rectangle2D.Double(target.getMinX() + inset, target.getMinY() + inset,
                Math.max(0, target.getWidth() - 2 * inset), Math.max(0, target.getHeight() - 2 * inset));
        return intersects(points, interior);
    }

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

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(value, maximum));
    }
}
