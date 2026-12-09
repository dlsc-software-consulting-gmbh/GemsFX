package com.dlsc.gemsfx.skins;

import com.dlsc.gemsfx.FxTestBase;
import com.dlsc.gemsfx.ContextHelpView.HelpMarker;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import org.junit.Test;

import java.awt.geom.Rectangle2D;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ContextHelpMarkerLayoutTest extends FxTestBase {

    @Test
    public void annotationsUseTheNearestEdgeInSpatialOrder() {
        runFx(() -> {
            ContextHelpMarkerLayout.Item topLeft = item(300, 130);
            ContextHelpMarkerLayout.Item topRight = item(600, 130);
            ContextHelpMarkerLayout.Item left = item(170, 300);
            ContextHelpMarkerLayout.Item right = item(830, 300);
            ContextHelpMarkerLayout.Item bottom = item(500, 470);
            Bounds image = new BoundingBox(160, 120, 680, 360);
            List<List<ContextHelpMarkerLayout.Placement>> pages = ContextHelpMarkerLayout.layout(
                    Arrays.asList(topRight, right, bottom, left, topLeft), 1000, 600, image);
            assertEquals(1, pages.size());
            List<ContextHelpMarkerLayout.Placement> page = pages.get(0);
            assertTrue("Top annotations must follow their targets from left to right",
                    indexOf(page, topLeft) < indexOf(page, topRight));
            assertTrue("Annotations on the same edge must not reverse their targets",
                    placement(page, topLeft).bounds.getMaxX() < placement(page, topRight).bounds.getMinX());
            assertTrue(placement(page, topLeft).bounds.getMaxY() <= image.getMinY());
            assertTrue(placement(page, topRight).bounds.getMaxY() <= image.getMinY());
            assertTrue(placement(page, left).bounds.getMaxX() <= image.getMinX());
            assertTrue(placement(page, right).bounds.getMinX() >= image.getMaxX());
            assertTrue(placement(page, bottom).bounds.getMinY() >= image.getMaxY());
        });
    }

    @Test
    public void spaciousLaneCanContainMoreThanFiveMarkers() {
        runFx(() -> {
            List<ContextHelpMarkerLayout.Item> items = Arrays.asList(item(220, 130), item(320, 130), item(420, 130),
                    item(520, 130), item(620, 130), item(720, 130), item(820, 130));
            List<List<ContextHelpMarkerLayout.Placement>> pages = ContextHelpMarkerLayout.layout(items, 1000, 600,
                    new BoundingBox(160, 120, 680, 360));
            assertEquals("Markers should only be paginated when space requires it", 1, pages.size());
            assertEquals(items.size(), pages.get(0).size());
            for (int i = 1; i < items.size(); i++) {
                assertTrue("Labels must follow their targets along the lane",
                        placement(pages.get(0), items.get(i - 1)).bounds.getMaxX()
                                <= placement(pages.get(0), items.get(i)).bounds.getMinX());
            }
        });
    }

    private static int indexOf(List<ContextHelpMarkerLayout.Placement> page, ContextHelpMarkerLayout.Item item) {
        return page.indexOf(placement(page, item));
    }

    private static ContextHelpMarkerLayout.Placement placement(List<ContextHelpMarkerLayout.Placement> page, ContextHelpMarkerLayout.Item item) {
        return page.stream().filter(p -> p.item == item).findFirst().get();
    }

    @Test
    public void linesAvoidOtherMarkerHandles() {
        runFx(() -> {
            List<List<ContextHelpMarkerLayout.Placement>> pages = ContextHelpMarkerLayout.layout(
                    Arrays.asList(item(150, 100), item(90, 100)),
                    300, 200, new BoundingBox(60, 20, 180, 160));
            assertEquals("The existing route should be redirected rather than splitting the page", 1, pages.size());
            Rectangle2D handle = new Rectangle2D.Double(80, 90, 20, 20);
            List<Point2D> route = pages.get(0).get(0).route;
            for (int i = 1; i < route.size(); i++) {
                Point2D a = route.get(i - 1);
                Point2D b = route.get(i);
                assertTrue("The route must avoid the later marker",
                        !handle.intersectsLine(a.getX(), a.getY(), b.getX(), b.getY()));
            }
        });
    }

    @Test
    public void layoutsCanUseBentRoutes() {
        runFx(() -> {
            List<ContextHelpMarkerLayout.Item> items = Arrays.asList(item(149, 148), item(80, 93),
                    item(96, 55), item(187, 143), item(235, 93));
            List<List<ContextHelpMarkerLayout.Placement>> pages = ContextHelpMarkerLayout.layout(
                    items, 260, 180, new BoundingBox(40, 30, 180, 120));
            boolean found = false;
            for (List<ContextHelpMarkerLayout.Placement> page : pages) {
                for (ContextHelpMarkerLayout.Placement placement : page) {
                    found |= placement.route.size() > 2;
                    for (int i = 1; i < placement.route.size(); i++) {
                        Point2D a = placement.route.get(i - 1);
                        Point2D b = placement.route.get(i);
                        assertTrue("Every route segment must be orthogonal",
                                a.getX() == b.getX() || a.getY() == b.getY());
                    }
                }
            }
            assertTrue("A constrained layout must be able to use bends", found);
        });
    }

    @Test
    public void fallbackRouteStillEndsAlongTitleEdge() {
        runFx(() -> {
            ContextHelpMarkerLayout.Item item = item(5, 5);
            ContextHelpMarkerLayout.Placement placement = ContextHelpMarkerLayout.layout(
                    Arrays.asList(item), 10, 10, new BoundingBox(0, 0, 10, 10)).get(0).get(0);
            Point2D end = placement.route.get(placement.route.size() - 1);
            Point2D previous = placement.route.get(placement.route.size() - 2);
            assertTrue("The fallback must end at a title corner",
                    (end.getX() == placement.bounds.getMinX() || end.getX() == placement.bounds.getMaxX())
                            && (end.getY() == placement.bounds.getMinY() || end.getY() == placement.bounds.getMaxY()));
            assertTrue("The final segment must follow a title edge",
                    !end.equals(previous) && (end.getX() == previous.getX() || end.getY() == previous.getY()));
        });
    }

    private static ContextHelpMarkerLayout.Item item(double x, double y) {
        ContextHelpViewSkin.MarkerView view = new ContextHelpViewSkin.MarkerView(new HelpMarker(),
                new BoundingBox(0, 0, 300, 200), new BoundingBox(x, y, 0, 0), javafx.geometry.Insets.EMPTY);
        view.setPrefSize(20, 20);
        return new ContextHelpMarkerLayout.Item(view, new Point2D(x, y), 70, 30);
    }
}
