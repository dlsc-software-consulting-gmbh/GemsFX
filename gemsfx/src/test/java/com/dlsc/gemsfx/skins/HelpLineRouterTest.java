package com.dlsc.gemsfx.skins;

import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import org.junit.Test;

import java.awt.geom.Rectangle2D;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class HelpLineRouterTest {

    @Test
    public void prefersStraightOrthogonalLineWhenPossible() {
        List<Point2D> route = HelpLineRouter.route(new Point2D(10, 50),
                new BoundingBox(190, 40, 40, 20), Collections.emptyList(), 300, 200, 2);

        assertNotNull(route);
        assertEquals(2, route.size());
        assertOrthogonal(route);
        assertEquals(50, route.get(1).getY(), 0);
    }

    @Test
    public void usesOneBendWhenTargetsAreNotAligned() {
        List<Point2D> route = HelpLineRouter.route(new Point2D(10, 10),
                new BoundingBox(190, 100, 40, 20), Collections.emptyList(), 300, 200, 2);

        assertNotNull(route);
        assertEquals(3, route.size());
        assertOrthogonal(route);
    }

    @Test
    public void routesAroundObstacleWithTwoBends() {
        Bounds obstacle = new BoundingBox(80, 20, 40, 60);
        List<Point2D> route = HelpLineRouter.route(new Point2D(10, 50),
                new BoundingBox(190, 40, 40, 20), Collections.singletonList(obstacle), 300, 200, 2);

        assertNotNull(route);
        assertEquals(4, route.size());
        assertOrthogonal(route);
        Rectangle2D rectangle = new Rectangle2D.Double(80, 20, 40, 60);
        for (int i = 1; i < route.size(); i++) {
            Point2D start = route.get(i - 1);
            Point2D end = route.get(i);
            assertFalse(rectangle.intersectsLine(start.getX(), start.getY(), end.getX(), end.getY()));
        }
    }

    @Test
    public void returnsNoRouteWhenObstacleBlocksAllPaths() {
        Bounds obstacle = new BoundingBox(80, 0, 40, 200);
        assertNull(HelpLineRouter.route(new Point2D(10, 50),
                new BoundingBox(190, 40, 40, 20), Collections.singletonList(obstacle), 300, 200, 2));
    }

    private static void assertOrthogonal(List<Point2D> points) {
        for (int i = 1; i < points.size(); i++) {
            Point2D first = points.get(i - 1);
            Point2D second = points.get(i);
            assertTrue(first.getX() == second.getX() || first.getY() == second.getY());
            assertNotEquals(first, second);
        }
    }
}
