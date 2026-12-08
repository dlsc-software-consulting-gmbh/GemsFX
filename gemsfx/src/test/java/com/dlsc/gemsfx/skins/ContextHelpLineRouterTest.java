package com.dlsc.gemsfx.skins;

import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import org.junit.Test;

import java.awt.geom.Rectangle2D;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class ContextHelpLineRouterTest {

    @Test
    public void prefersStraightOrthogonalLineWhenPossible() {
        List<Point2D> route = ContextHelpLineRouter.route(new Point2D(10, 40),
                new BoundingBox(190, 40, 40, 20), Collections.emptyList(), 300, 200, 2);

        assertNotNull(route);
        assertEquals(2, route.size());
        assertOrthogonal(route);
        assertEquals(40, route.get(1).getY(), 0);
    }

    @Test
    public void finalSegmentFollowsAnEdgeOfTheTitle() {
        Bounds title = new BoundingBox(100, 100, 40, 20);
        for (Point2D start : new Point2D[]{new Point2D(120, 10), new Point2D(120, 190),
                new Point2D(10, 110), new Point2D(290, 110)}) {
            List<Point2D> route = ContextHelpLineRouter.route(start, title, Collections.emptyList(), 300, 200, 2);
            assertNotNull(route);
            Point2D end = route.get(route.size() - 1);
            Point2D previous = route.get(route.size() - 2);
            boolean verticalEdge = end.getX() == previous.getX()
                    && (end.getX() == title.getMinX() || end.getX() == title.getMaxX());
            boolean horizontalEdge = end.getY() == previous.getY()
                    && (end.getY() == title.getMinY() || end.getY() == title.getMaxY());
            assertTrue("Final segment must follow a title edge: " + route, verticalEdge || horizontalEdge);
        }
    }

    @Test
    public void usesOneBendWhenTargetsAreNotAligned() {
        List<Point2D> route = ContextHelpLineRouter.route(new Point2D(10, 10),
                new BoundingBox(190, 100, 40, 20), Collections.emptyList(), 300, 200, 2);

        assertNotNull(route);
        assertEquals(3, route.size());
        assertOrthogonal(route);
    }

    @Test
    public void routesAroundObstacleWithTwoBends() {
        Bounds obstacle = new BoundingBox(80, 20, 40, 60);
        List<Point2D> route = ContextHelpLineRouter.route(new Point2D(10, 50),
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
        assertNull(ContextHelpLineRouter.route(new Point2D(10, 50),
                new BoundingBox(190, 40, 40, 20), Collections.singletonList(obstacle), 300, 200, 2));
    }

    @Test
    public void rejectsExtremeDetourAroundObstacle() {
        Bounds obstacle = new BoundingBox(180, 0, 20, 450);
        assertNull("An extreme detour should allow the layout to try another page",
                ContextHelpLineRouter.route(new Point2D(100, 100), new BoundingBox(300, 100, 40, 20),
                        Collections.singletonList(obstacle), 600, 600, 2));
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
