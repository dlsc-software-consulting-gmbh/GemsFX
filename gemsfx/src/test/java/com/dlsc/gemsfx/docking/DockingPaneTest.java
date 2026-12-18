package com.dlsc.gemsfx.docking;

import com.dlsc.gemsfx.FxTestBase;
import com.dlsc.gemsfx.GlassPane;
import com.dlsc.gemsfx.skins.DockingPaneSkin;
import com.dlsc.gemsfx.util.GemsFXAtlantaFX;
import com.dlsc.gemsfx.util.ResourceBundleManager;
import javafx.animation.AnimationTimer;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.css.PseudoClass;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.geometry.Orientation;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.input.DragEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import org.junit.Test;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.lang.reflect.Method;

import static org.junit.Assert.*;

public class DockingPaneTest extends FxTestBase {

    @Test
    public void overflowingContentIsClippedToItsContainerAfterResizing() {
        runFx(() -> {
            Rectangle overflow = new Rectangle(-100, -100, 2000, 2000);
            overflow.setFill(Color.MAGENTA);
            overflow.setManaged(false);
            StackPane content = new StackPane(overflow);
            Rectangle applicationClip = new Rectangle(-100, -100, 2000, 2000);
            content.setClip(applicationClip);
            DockingContext context = context(new Dockable("a", "A", content));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            layout(pane);
            Region container = (Region) pane.lookup(".docking-tab-content");
            container.setManaged(false);

            for (double width : new double[]{300, 150, 450}) {
                container.resize(width, 120);
                container.layout();
                SnapshotParameters parameters = new SnapshotParameters();
                parameters.setFill(Color.TRANSPARENT);
                parameters.setViewport(new Rectangle2D(
                        container.getLayoutX() - 20, container.getLayoutY() - 20, width + 40, 160));

                Rectangle2D visibleContent = coloredBounds(container.snapshot(parameters, null), Color.MAGENTA);

                assertEquals(20, visibleContent.getMinX(), 0);
                assertEquals(20, visibleContent.getMinY(), 0);
                assertEquals(width, visibleContent.getWidth(), 0);
                assertEquals(120, visibleContent.getHeight(), 0);
                assertSame(applicationClip, content.getClip());
            }
        });
    }

    private static class EventTestDockingPaneSkin extends DockingPaneSkin {
        private int dragStarts;

        private EventTestDockingPaneSkin(DockingPane pane) {
            super(pane);
        }

        @Override
        protected boolean startDockableDrag(Node title, String dockableId) {
            dragStarts++;
            return true;
        }
    }

    private static DockingContext context(Dockable... dockables) {
        return new DockingContext((creationPane, id) -> {
            for (Dockable d : dockables) {
                if (d.getId().equals(id)) {
                    return Optional.of(d);
                }
            }
            return Optional.empty();
        }, pane -> {
            Stage stage = new Stage();
            stage.setScene(new Scene(pane));
            return stage;
        });
    }

    private static Dockable dockable(String id) {
        return new Dockable(id, "Title " + id, new Label("Content " + id));
    }

    private static void press(Node node, KeyCode code) {
        Event.fireEvent(node, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }

    private static void mouse(Node node, EventType<MouseEvent> type, boolean stillSincePress) {
        Event.fireEvent(node, new MouseEvent(type, 5, 5, 105, 105, MouseButton.PRIMARY, 1,
                false, false, false, false, type == MouseEvent.MOUSE_PRESSED, false, false,
                false, false, stillSincePress, new PickResult(node, 5, 5)));
    }

    private static void fireDragDetected(Node node, boolean shiftDown) {
        Event.fireEvent(node, new MouseEvent(MouseEvent.DRAG_DETECTED, 5, 5, 105, 105, MouseButton.PRIMARY, 1,
                shiftDown, false, false, false, true, false, false, false, false, true,
                new PickResult(node, 5, 5)));
    }

    private static DragEvent fireDragEvent(Node target, EventType<DragEvent> type, Node source, double x, double y) {
        DragEvent event = new DragEvent(source, target, type, null, x, y, 400, 300, TransferMode.MOVE,
                source, target, new PickResult(target, x, y));
        Event.fireEvent(target, event);
        return event;
    }

    private static void doubleClick(Node node) {
        Event.fireEvent(node, new MouseEvent(MouseEvent.MOUSE_CLICKED, 5, 5, 105, 105, MouseButton.PRIMARY, 2,
                false, false, false, false, false, false, false,
                false, false, true, new PickResult(node, 5, 5)));
    }

    private static void shiftDoubleClick(Node node) {
        Event.fireEvent(node, new MouseEvent(MouseEvent.MOUSE_CLICKED, 5, 5, 105, 105, MouseButton.PRIMARY, 2,
                true, false, false, false, false, false, false,
                false, false, true, new PickResult(node, 5, 5)));
    }

    @Test
    public void shiftDoubleClickTogglesPaddedTabGroupOverlayWithoutEditingTitle() {
        runFx(() -> {
            Dockable a = dockable("a");
            Dockable b = dockable("b");
            Dockable c = dockable("c");
            DockingContext context = context(a, b, c);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            context.openDockable(pane, "c", DockingPosition.RIGHT);
            Scene scene = new Scene(new StackPane(pane), 800, 600);
            scene.getRoot().applyCss();
            scene.getRoot().layout();

            shiftDoubleClick(title(pane, "a"));
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            Node overlay = pane.lookup(".docking-maximized-overlay");
            assertNotNull("Shift-double-click should maximize the tab group", overlay);
            GlassPane glass = (GlassPane) pane.lookup(".glass-pane");
            assertNotNull("A glass pane should cover the background", glass);
            assertTrue(glass.isVisible());
            assertTrue(glass.getOpacity() > 0 && glass.getOpacity() < 1);
            assertTrue(((StackPane) overlay.getParent()).getChildren().indexOf(glass)
                    < ((StackPane) overlay.getParent()).getChildren().indexOf(overlay));
            assertNull(pane.lookup(".docking-tab-title-editor"));
            assertSame(a, pane.getActiveDockable());
            assertNotNull(title(pane, "b"));
            Bounds bounds = title(pane, "a").getParent().getParent().localToScene(
                    title(pane, "a").getParent().getParent().getBoundsInLocal());
            Bounds paneBounds = pane.localToScene(pane.getBoundsInLocal());
            assertTrue(bounds.getMinX() > paneBounds.getMinX());
            assertTrue(bounds.getMinY() > paneBounds.getMinY());
            assertTrue(bounds.getMaxX() < paneBounds.getMaxX());
            assertTrue(bounds.getMaxY() < paneBounds.getMaxY());
            DockingLayoutNode layout = pane.getLayoutRoot();

            shiftDoubleClick(title(pane, "a"));
            assertNull(pane.lookup(".docking-maximized-overlay"));
            assertNull(pane.lookup(".glass-pane"));
            assertSame(layout, pane.getLayoutRoot());
        });
    }

    @Test
    public void programmaticMaximizeFollowsTabSelectionAndClearsOnClose() {
        runFx(() -> {
            Dockable a = dockable("a");
            Dockable b = dockable("b");
            Dockable c = dockable("c");
            DockingContext context = context(a, b, c);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            context.openDockable(pane, "c", DockingPosition.RIGHT);
            Scene scene = new Scene(new StackPane(pane), 800, 600);
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            pane.setMaximizedDockable(a);
            assertSame(a, pane.getMaximizedDockable());
            assertSame(a, pane.getActiveDockable());
            assertTrue(pane.lookup(".docking-split").isDisabled());
            assertFalse(title(pane, "a").isDisabled());
            pane.selectDockable("b");
            assertSame(b, pane.getMaximizedDockable());
            assertTrue(context.requestCloseDockable(b));
            assertSame(a, pane.getMaximizedDockable());
            assertNotNull(pane.lookup(".docking-maximized-overlay"));
            assertTrue(context.requestCloseDockable(a));
            assertNull(pane.getMaximizedDockable());
            assertNull(pane.lookup(".docking-maximized-overlay"));
        });
    }

    @Test
    public void maximizedPaneRejectsDockingMovesIntoOutOfAndWithinIt() {
        runFx(() -> {
            DockingContext context = new DockingContext((creationPane, id) -> Optional.of(dockable(id)), pane -> new Stage());
            DockingPane pane = context.createPane();
            Dockable a = context.openDockable(pane, "a", DockingPosition.CENTER).orElseThrow();
            context.openDockable(pane, "b", DockingPosition.CENTER);
            context.openDockable(pane, "c", DockingPosition.RIGHT);
            DockingPane other = context.createPane();
            context.openDockable(other, "x", DockingPosition.CENTER);
            DockingPane third = context.createPane();
            context.openDockable(third, "y", DockingPosition.CENTER);
            pane.setMaximizedDockable(a);
            DockingLayoutNode before = pane.getLayoutRoot();
            DockingLayoutNode otherBefore = other.getLayoutRoot();

            assertFalse(pane.canMoveDockable("a", "c", DockingPosition.CENTER));
            assertFalse(pane.moveDockable("a", "c", DockingPosition.CENTER));
            assertFalse(other.canMoveDockable("c", "x", DockingPosition.CENTER));
            assertFalse(other.moveDockable("c", "x", DockingPosition.CENTER));
            assertFalse(pane.canMoveDockable("x", "a", DockingPosition.CENTER));
            assertFalse(pane.moveDockable("x", "a", DockingPosition.CENTER));
            assertFalse(other.canMoveDockableToPaneEdge("a", DockingPosition.LEFT));
            assertFalse(other.moveDockableToPaneEdge("a", DockingPosition.LEFT));
            assertFalse(pane.canMoveDockableToPaneEdge("x", DockingPosition.LEFT));
            assertFalse(pane.moveDockableToPaneEdge("x", DockingPosition.LEFT));
            assertFalse(context.canMoveTabGroup(other, "a", null, DockingPosition.LEFT));
            assertFalse(context.moveTabGroup(other, "a", null, DockingPosition.LEFT));
            assertFalse(context.canMoveTabGroup(pane, "x", null, DockingPosition.LEFT));
            assertFalse(context.moveTabGroup(pane, "x", null, DockingPosition.LEFT));
            assertSame(before, pane.getLayoutRoot());
            assertSame(otherBefore, other.getLayoutRoot());
            assertSame(a, pane.getMaximizedDockable());
            assertTrue(third.moveDockable("x", "y", DockingPosition.CENTER));

            pane.setMaximizedDockable(null);
            assertTrue(pane.moveDockable("x", "a", DockingPosition.CENTER));
        });
    }

    @Test
    public void maximizedPaneRejectsInternalAndWindowFloatingWithoutCreatingStages() {
        runFx(() -> {
            AtomicInteger stages = new AtomicInteger();
            DockingContext context = new DockingContext((creationPane, id) -> Optional.of(dockable(id)), pane -> {
                stages.incrementAndGet();
                Stage stage = new Stage();
                stage.setScene(new Scene(pane));
                return stage;
            });
            DockingPane pane = context.createPane();
            Dockable a = context.openDockable(pane, "a", DockingPosition.CENTER).orElseThrow();
            context.openDockable(pane, "b", DockingPosition.CENTER);
            context.openDockable(pane, "c", DockingPosition.RIGHT);
            pane.setMaximizedDockable(a);
            DockingLayoutNode before = pane.getLayoutRoot();
            for (String id : List.of("a", "c")) {
                assertNull(context.floatDockable(id, 100, 100));
                assertNull(context.floatTabGroup(id, 100, 100));
                context.floatDockableInternally(id, new Rectangle2D(40, 40, 400, 280));
                context.floatTabGroupInternally(id, new Rectangle2D(40, 40, 400, 280));
            }
            assertEquals(0, stages.get());
            assertTrue(pane.getFloatingGroups().isEmpty());
            assertSame(before, pane.getLayoutRoot());
            assertSame(a, pane.getMaximizedDockable());

            pane.setMaximizedDockable(null);
            context.floatTabGroupInternally("a", new Rectangle2D(40, 40, 400, 280));
            assertTrue(pane.isDockableFloating("a"));
            DockingPane floating = context.floatTabGroup("a", 100, 100);
            try {
                assertNotNull(floating);
                assertEquals(1, stages.get());
            } finally {
                ((Stage) floating.getScene().getWindow()).close();
            }
        });
    }

    @Test
    public void maximizedPaneDisablesDockingMenuActionsButKeepsSelectionCloseAndRestore() {
        runFx(() -> {
            DockingContext context = context(dockable("a"), dockable("b"), dockable("f"));
            DockingPane pane = context.createPane();
            Dockable a = context.openDockable(pane, "a", DockingPosition.CENTER).orElseThrow();
            context.openDockable(pane, "b", DockingPosition.CENTER);
            context.openDockable(pane, "f", DockingPosition.RIGHT);
            context.floatDockableInternally("f", new Rectangle2D(40, 40, 400, 280));
            layout(pane);
            pane.setMaximizedDockable(a);
            pane.applyCss();
            pane.layout();
            for (String action : List.of("docking-group-float", "docking-tab-float-internally",
                    "docking-group-float-internally")) {
                assertTrue(groupMenuItem(pane, "a", action).isDisable());
            }
            MenuItem dock = groupMenuItem(pane, "f", "docking-group-dock");
            assertTrue(dock.isDisable());
            dock.fire();
            assertTrue(pane.isDockableFloating("f"));
            assertFalse(groupMenuItem(pane, "a", "docking-group-close-all").isDisable());
            assertFalse(groupMenuItem(pane, "a", "docking-group-maximize").isDisable());
            pane.selectDockable("b");
            assertEquals("b", pane.getMaximizedDockable().getId());
            assertTrue(groupMenuItem(pane, "b", "docking-group-float").isDisable());

            groupMenuItem(pane, "b", "docking-group-maximize").fire();
            assertNull(pane.getMaximizedDockable());
            assertFalse(groupMenuItem(pane, "a", "docking-group-float").isDisable());
            assertFalse(groupMenuItem(pane, "a", "docking-tab-float-internally").isDisable());
            assertFalse(groupMenuItem(pane, "a", "docking-group-float-internally").isDisable());
            assertFalse(groupMenuItem(pane, "f", "docking-group-dock").isDisable());
        });
    }

    @Test
    public void dockGroupMenuActionTracksDockingEnabled() {
        runFx(() -> {
            DockingContext context = context(dockable("a"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.floatDockableInternally("a", new Rectangle2D(25, 30, 300, 180));
            layout(pane);
            MenuItem dockGroup = groupMenuItem(pane, "a", "docking-group-dock");

            assertFalse(dockGroup.isDisable());
            context.setDockingEnabled(false);
            assertTrue(dockGroup.isDisable());
            dockGroup.fire();
            assertTrue(pane.isDockableFloating("a"));
            context.setDockingEnabled(true);
            assertFalse(dockGroup.isDisable());
        });
    }

    @Test
    public void maximizationDoesNotChangeDividerPositionsOrSurviveLayoutRestore() {
        runFx(() -> {
            Dockable a = dockable("a");
            Dockable b = dockable("b");
            DockingContext context = context(a, b);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.RIGHT);
            Scene scene = new Scene(new StackPane(pane), 800, 600);
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            pane.updateDividerPositions(List.of(), List.of(0.3));
            DockingLayout layout = context.getLayout();
            pane.setMaximizedDockable(a);
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            assertEquals(List.of(0.3), ((DockingLayoutNode.Split) pane.getLayoutRoot()).getDividerPositions());
            context.restoreLayout(layout);
            assertNull(pane.getMaximizedDockable());
            assertNull(pane.lookup(".docking-maximized-overlay"));
            assertEquals(List.of(0.3), ((DockingLayoutNode.Split) pane.getLayoutRoot()).getDividerPositions());
        });
    }

    @Test
    public void maximizedGroupTracksNewTabsAndRestoresWhenAnotherGroupIsSelected() {
        runFx(() -> {
            Dockable a = dockable("a");
            Dockable b = dockable("b");
            Dockable c = dockable("c");
            DockingContext context = context(a, b, c);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "c", DockingPosition.RIGHT);
            new Scene(new StackPane(pane), 800, 600).getRoot().applyCss();
            pane.setMaximizedDockable(a);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            assertSame(b, pane.getActiveDockable());
            assertSame(b, pane.getMaximizedDockable());
            assertNotNull(pane.lookup(".docking-maximized-overlay"));
            pane.selectDockable("c");
            assertNull(pane.getMaximizedDockable());
            assertNull(pane.lookup(".docking-maximized-overlay"));
        });
    }

    @Test
    public void maximizingAndRestoringKeepsFocusInContent() throws InterruptedException {
        TextField input = invoke(TextField::new);
        DockingPane pane = invoke(() -> {
            Dockable dockable = new Dockable("a", "A", new StackPane(input));
            DockingContext context = context(dockable, dockable("b"));
            DockingPane result = context.createPane();
            context.openDockable(result, "a", DockingPosition.CENTER);
            context.openDockable(result, "b", DockingPosition.RIGHT);
            result.selectDockable("a");
            Stage stage = new Stage();
            stage.setScene(new Scene(new StackPane(result), 500, 400));
            stage.show();
            stage.requestFocus();
            return result;
        });
        try {
            waitForFxEvents();
            runFx(() -> {
                Dockable dockable = pane.getActiveDockable();
                input.requestFocus();
                assertSame(input, pane.getScene().getFocusOwner());
                pane.setMaximizedDockable(dockable);
            });
            waitForPulses();
            runFx(() -> {
                assertSame(input, pane.getScene().getFocusOwner());
                assertTrue(input.isFocused());
                pane.setMaximizedDockable(null);
            });
            waitForPulses();
            runFx(() -> {
                assertSame(input, pane.getScene().getFocusOwner());
                assertTrue(input.isFocused());
            });
        } finally {
            runFx(() -> ((Stage) pane.getScene().getWindow()).close());
        }
    }

    @Test
    public void restoringDoesNotStealFocusChangedDuringRebuild() throws InterruptedException {
        TextField input = invoke(TextField::new);
        Button outside = invoke(Button::new);
        DockingPane pane = invoke(() -> {
            Dockable dockable = new Dockable("a", "A", input);
            DockingContext context = context(dockable, dockable("b"));
            DockingPane result = context.createPane();
            context.openDockable(result, "a", DockingPosition.CENTER);
            context.openDockable(result, "b", DockingPosition.RIGHT);
            result.selectDockable("a");
            Stage stage = new Stage();
            stage.setScene(new Scene(new StackPane(result, outside), 500, 400));
            stage.show();
            stage.requestFocus();
            return result;
        });
        try {
            waitForFxEvents();
            runFx(() -> {
                input.requestFocus();
                pane.setMaximizedDockable(pane.getActiveDockable());
            });
            waitForPulses();
            runFx(() -> {
                assertSame(input, pane.getScene().getFocusOwner());
                input.sceneProperty().addListener((obs, previous, current) -> {
                    if (current == null) {
                        outside.requestFocus();
                    }
                });
                pane.setMaximizedDockable(null);
            });
            waitForPulses();
            runFx(() -> assertSame(outside, pane.getScene().getFocusOwner()));
        } finally {
            runFx(() -> ((Stage) pane.getScene().getWindow()).close());
        }
    }

    private static void waitForPulses() throws InterruptedException {
        CountDownLatch pulses = new CountDownLatch(1);
        runFx(() -> new AnimationTimer() {
            private int count;

            @Override
            public void handle(long now) {
                if (++count == 2) {
                    stop();
                    pulses.countDown();
                }
            }
        }.start());
        assertTrue("Timed out waiting for JavaFX pulses", pulses.await(10, TimeUnit.SECONDS));
    }

    private static TextField titleEditor(DockingPane pane) {
        pane.applyCss();
        pane.layout();
        TextField editor = (TextField) pane.lookup(".docking-tab-title-editor");
        assertNotNull("Double-clicking a tab should open its title editor", editor);
        return editor;
    }

    private static List<Node> titles(DockingPane pane) {
        List<Node> titles = new ArrayList<>();
        for (Node node : pane.lookupAll(".docking-tab")) {
            if (node.getProperties().containsKey("docking.dockable-id")) {
                titles.add(node);
            }
        }
        return titles;
    }

    private static Node title(DockingPane pane, String id) {
        for (Node node : titles(pane)) {
            if (id.equals(node.getProperties().get("docking.dockable-id"))) {
                return node;
            }
        }
        throw new AssertionError("no title for " + id);
    }

    private static Object invokeSkinPrivate(DockingPaneSkin skin, String name, Class<?>[] types, Object... args) {
        try {
            Method method = DockingPaneSkin.class.getDeclaredMethod(name, types);
            method.setAccessible(true);
            return method.invoke(skin, args);
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    private static Rectangle2D coloredBounds(Image image, Color expected) {
        int minX = (int) image.getWidth();
        int minY = (int) image.getHeight();
        int maxX = -1;
        int maxY = -1;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                Color actual = image.getPixelReader().getColor(x, y);
                if (actual.getOpacity() > 0.5
                        && Math.abs(actual.getRed() - expected.getRed()) < 0.02
                        && Math.abs(actual.getGreen() - expected.getGreen()) < 0.02
                        && Math.abs(actual.getBlue() - expected.getBlue()) < 0.02) {
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    maxX = Math.max(maxX, x);
                    maxY = Math.max(maxY, y);
                }
            }
        }
        assertTrue("The drag image must contain the dockable's rendered content; center pixel: "
                        + image.getPixelReader().getColor((int) image.getWidth() / 2, (int) image.getHeight() / 2),
                maxX >= minX && maxY >= minY);
        return new Rectangle2D(minX, minY, maxX - minX + 1, maxY - minY + 1);
    }

    @Test
    public void toolbarTracksInitialValueReplacementAndRemovalBeforeTabButtons() {
        runFx(() -> {
            Dockable dockable = dockable("a");
            Button initial = new Button("Initial");
            dockable.setToolbar(initial);
            DockingTab tab = new DockingTab(context(dockable), dockable);
            Node help = tab.lookup(".docking-tab-help-button");
            assertNotNull(initial.getParent());
            assertTrue(help.getParent().getChildrenUnmodifiable().indexOf(initial.getParent())
                    < help.getParent().getChildrenUnmodifiable().indexOf(help));

            Button replacement = new Button("Replacement");
            dockable.toolbarProperty().set(replacement);
            assertNull(initial.getParent());
            assertNotNull(replacement.getParent());
            assertTrue(help.getParent().getChildrenUnmodifiable().indexOf(replacement.getParent())
                    < help.getParent().getChildrenUnmodifiable().indexOf(help));
            dockable.setToolbar(null);
            assertNull(replacement.getParent());
            Node host = tab.lookup(".docking-tab-toolbar");
            assertTrue(host == null || !host.isManaged());

            dockable.setToolbar(initial);
            assertNotNull(initial.getParent());
            assertTrue(initial.getParent().isManaged());
        });
    }

    @Test
    public void tabActionsFadeTogetherAndReleaseTitleSpaceWhenHidden() throws InterruptedException {
        class HoverableTab extends DockingTab {
            HoverableTab(Dockable dockable) {
                super(context(dockable), dockable);
            }

            void hover(boolean hovered) {
                setHover(hovered);
            }
        }
        double[] hiddenTitleWidth = new double[1];
        CountDownLatch fadedIn = new CountDownLatch(1);
        HoverableTab tab = invoke(() -> {
            Dockable dockable = dockable("a");
            Button toolbar = new Button("Action");
            dockable.setToolbar(toolbar);
            dockable.setOnHelp(() -> {});
            dockable.getMenuItems().add(new MenuItem("Inspect"));
            HoverableTab header = new HoverableTab(dockable);
            new Scene(header, 500, 40);
            header.applyCss();
            header.resize(500, 40);
            header.layout();
            Node actions = header.lookup(".docking-tab-close-button").getParent();
            assertEquals(0, actions.getOpacity(), 0);
            assertFalse(actions.isManaged());
            for (String selector : List.of(".docking-tab-toolbar", ".docking-tab-menu-button", ".docking-tab-help-button")) {
                assertSame(actions, header.lookup(selector).getParent());
            }
            hiddenTitleWidth[0] = header.lookup(".docking-tab-title").getLayoutBounds().getWidth();
            actions.opacityProperty().addListener((obs, oldValue, newValue) -> {
                if (newValue.doubleValue() == 1) {
                    fadedIn.countDown();
                }
            });
            header.hover(true);
            return header;
        });
        assertTrue("Tab actions must fade in on hover", fadedIn.await(5, TimeUnit.SECONDS));
        CountDownLatch fadedOut = new CountDownLatch(1);
        runFx(() -> {
            Node actions = tab.lookup(".docking-tab-close-button").getParent();
            assertEquals(1, actions.getOpacity(), 0);
            assertTrue(actions.isManaged());
            tab.layout();
            assertTrue(tab.lookup(".docking-tab-title").getLayoutBounds().getWidth() < hiddenTitleWidth[0]);
            actions.opacityProperty().addListener((obs, oldValue, newValue) -> {
                if (newValue.doubleValue() == 0) {
                    fadedOut.countDown();
                }
            });
            tab.hover(false);
        });
        assertTrue("Tab actions must fade out when hover ends", fadedOut.await(5, TimeUnit.SECONDS));
        runFx(() -> {
            Node actions = tab.lookup(".docking-tab-close-button").getParent();
            assertFalse(actions.isManaged());
            tab.layout();
            assertEquals(hiddenTitleWidth[0], tab.lookup(".docking-tab-title").getLayoutBounds().getWidth(), 0);
        });
    }

    @Test
    public void tabHeightIsIndependentOfActionContentAndScalesWithFontSize() {
        runFx(() -> {
            Dockable dockable = dockable("a");
            dockable.setOnHelp(() -> {});
            dockable.getMenuItems().add(new MenuItem("Inspect"));
            DockingContext context = context(dockable);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            layout(pane);
            Region tab = (Region) title(pane, "a");
            Node actions = tab.lookup(".docking-tab-actions");

            tab.setStyle("-fx-font-size: 20px;");
            pane.resize(220, 400);
            pane.applyCss();
            pane.layout();
            for (double toolbarHeight : new double[]{0, 48, 72, 0}) {
                if (toolbarHeight == 0) {
                    dockable.setToolbar(null);
                } else {
                    Region toolbar = new Region();
                    toolbar.setMinHeight(toolbarHeight);
                    toolbar.setPrefHeight(toolbarHeight);
                    toolbar.setPrefWidth(60);
                    dockable.setToolbar(toolbar);
                }
                pane.applyCss();
                pane.layout();
                assertFalse(actions.isManaged());
                double hiddenHeight = tab.getHeight();
                double hiddenMinHeight = tab.minHeight(-1);
                double hiddenPrefHeight = tab.prefHeight(-1);
                assertEquals("Content must not determine the tab height", 50, hiddenHeight, 0);
                assertEquals(50, hiddenMinHeight, 0);
                assertEquals(50, tab.maxHeight(-1), 0);

                actions.setOpacity(1);
                pane.layout();
                assertTrue(actions.isManaged());
                assertEquals("Hover must not change the tab height", hiddenHeight, tab.getHeight(), 0);
                assertEquals(hiddenMinHeight, tab.minHeight(-1), 0);
                assertEquals(hiddenPrefHeight, tab.prefHeight(-1), 0);
                Region label = (Region) tab.lookup(".docking-tab-title");
                double availableHeight = tab.getHeight() - tab.getInsets().getTop() - tab.getInsets().getBottom();
                for (String selector : List.of(".docking-tab-title", ".docking-tab-actions",
                        ".docking-tab-toolbar", ".docking-tab-menu-button", ".docking-tab-help-button",
                        ".docking-tab-close-button")) {
                    Region child = (Region) tab.lookup(selector);
                    if (child.isManaged()) {
                        assertEquals(selector, availableHeight, child.getHeight(), 0);
                        Bounds bounds = tab.sceneToLocal(child.localToScene(child.getLayoutBounds()));
                        assertEquals(selector, tab.getInsets().getTop() + availableHeight / 2,
                                (bounds.getMinY() + bounds.getMaxY()) / 2, 0);
                        if (child != label) {
                            assertEquals(selector, Math.max(child.minWidth(availableHeight),
                                    child.prefWidth(availableHeight)), child.getWidth(), 0);
                        }
                    }
                }
                assertEquals(tab.getInsets().getTop(), label.getLayoutY(), 0);
                if (dockable.getToolbar() != null) {
                    Region toolbar = (Region) dockable.getToolbar();
                    assertEquals(availableHeight, toolbar.getHeight(), 0);
                    assertEquals(toolbar.prefWidth(availableHeight), toolbar.getWidth(), 0);
                }

                actions.setOpacity(0);
                pane.layout();
                assertEquals(hiddenHeight, tab.getHeight(), 0);
            }
            tab.setStyle("-fx-font-size: 16px;");
            pane.applyCss();
            pane.layout();
            assertEquals(40, tab.getHeight(), 0);
            tab.setStyle("-fx-font-size: 16px; -fx-pref-height: 3em;");
            pane.applyCss();
            pane.layout();
            assertEquals("Applications can override the height through CSS", 48, tab.getHeight(), 0);
        });
    }

    @Test
    public void titleEditingPermissionCanBeBoundAndDisablingItCancelsAnEdit() {
        runFx(() -> {
            Dockable dockable = dockable("a");
            SimpleBooleanProperty allowed = new SimpleBooleanProperty(false);
            dockable.titleEditableProperty().bind(allowed);
            DockingContext context = context(dockable);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            layout(pane);

            dockable.setTitle("Programmatic rename");
            doubleClick(title(pane, "a"));
            assertNull(pane.lookup(".docking-tab-title-editor"));
            assertEquals("Programmatic rename", ((Label) title(pane, "a").lookup(".docking-tab-title")).getText());
            allowed.set(true);
            doubleClick(title(pane, "a"));
            titleEditor(pane).setText("Not allowed to commit");
            allowed.set(false);

            assertEquals("Programmatic rename", dockable.getTitle());
            assertNull(pane.lookup(".docking-tab-title-editor"));
            allowed.set(true);
            doubleClick(title(pane, "a"));
            assertEquals("Programmatic rename", titleEditor(pane).getText());
            press(titleEditor(pane), KeyCode.ESCAPE);
        });
    }

    @Test
    public void doubleClickEditsTitleAndEnterCommitsWithoutRebuildingTheTab() {
        runFx(() -> {
            Dockable dockable = dockable("a");
            DockingContext context = context(dockable);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            layout(pane);
            Node header = title(pane, "a");
            Label label = (Label) header.lookup(".docking-tab-title");
            doubleClick(label);
            TextField editor = titleEditor(pane);
            assertEquals("Title a", editor.getSelectedText());
            editor.setText("Renamed");
            assertEquals("Title a", dockable.getTitle());
            press(editor, KeyCode.ENTER);

            assertEquals("Renamed", dockable.getTitle());
            assertEquals("Renamed", label.getText());
            assertSame(header, title(pane, "a"));
            assertSame(dockable.getContent(), pane.lookup(".docking-tab-content").lookup(".label"));
            assertNull(pane.lookup(".docking-tab-title-editor"));
        });
    }

    @Test
    public void escapeAndBlankInputLeaveTheTitleUnchanged() {
        runFx(() -> {
            Dockable dockable = dockable("a");
            DockingContext context = context(dockable);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            layout(pane);

            doubleClick(title(pane, "a"));
            TextField editor = titleEditor(pane);
            editor.setText("Discarded");
            press(editor, KeyCode.ESCAPE);
            assertEquals("Title a", dockable.getTitle());
            assertNull(pane.lookup(".docking-tab-title-editor"));

            for (String blank : List.of("", " \t ")) {
                doubleClick(title(pane, "a"));
                titleEditor(pane).setText(blank);
                press(titleEditor(pane), KeyCode.ENTER);
                assertEquals("Title a", dockable.getTitle());
                assertNull(pane.lookup(".docking-tab-title-editor"));
            }
        });
    }

    @Test
    public void titleEditorDoesNotTriggerTabNavigationClosingOrDragging() {
        runFx(() -> {
            Dockable first = dockable("a");
            Dockable second = dockable("b");
            DockingContext context = context(first, second);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            layout(pane);
            Node header = title(pane, "b");
            doubleClick(header);
            TextField editor = titleEditor(pane);
            press(editor, KeyCode.LEFT);
            assertEquals(0, editor.getCaretPosition());
            assertEquals("", editor.getSelectedText());
            press(editor, KeyCode.DELETE);
            assertEquals("itle b", editor.getText());
            press(editor, KeyCode.SPACE);
            mouse(editor, MouseEvent.MOUSE_CLICKED, true);

            assertSame(second, pane.getActiveDockable());
            assertEquals(2, context.getDockables().size());
            assertSame(editor, titleEditor(pane));
            AtomicInteger drags = new AtomicInteger();
            header.addEventHandler(MouseEvent.DRAG_DETECTED, event -> drags.incrementAndGet());
            mouse(editor, MouseEvent.DRAG_DETECTED, false);
            assertEquals(0, drags.get());
        });
    }

    @Test
    public void disabledDockingContextDoesNotStartTabOrGroupDrags() {
        runFx(() -> {
            DockingContext context = context(dockable("a"), dockable("b"));
            DockingPane pane = context.createPane();
            Dockable a = context.openDockable(pane, "a", DockingPosition.CENTER).orElseThrow();
            context.openDockable(pane, "b", DockingPosition.CENTER);
            pane.setSkin(new EventTestDockingPaneSkin(pane));
            layout(pane);
            context.setDockingEnabled(false);

            Node title = title(pane, "a");
            fireDragDetected(title, false);
            fireDragDetected(title, true);

            EventTestDockingPaneSkin skin = (EventTestDockingPaneSkin) pane.getSkin();
            assertEquals(0, skin.dragStarts);
            assertTrue(pane.lookupAll(".docking-pane-edge-target").stream().noneMatch(Node::isVisible));
            assertSame(pane, a.getDockingPane());
        });
    }

    @Test
    public void disablingDockingDuringADragRejectsTheDrop() {
        runFx(() -> {
            DockingContext context = context(dockable("a"), dockable("x"));
            DockingPane source = context.createPane();
            Dockable a = context.openDockable(source, "a", DockingPosition.CENTER).orElseThrow();
            source.setSkin(new EventTestDockingPaneSkin(source));
            layout(source);
            DockingPane target = context.createPane();
            context.openDockable(target, "x", DockingPosition.CENTER);
            target.setSkin(new EventTestDockingPaneSkin(target));
            layout(target);

            Node dragged = title(source, "a");
            fireDragDetected(dragged, false);
            context.setDockingEnabled(false);
            fireDragEvent(target, DragEvent.DRAG_OVER, dragged, target.getWidth() / 2, target.getHeight() / 2);

            assertFalse(target.lookup(".docking-drop-zone-preview").isVisible());
            DragEvent dropped = fireDragEvent(target, DragEvent.DRAG_DROPPED, dragged,
                    target.getWidth() / 2, target.getHeight() / 2);
            assertFalse(dropped.isDropCompleted());
            assertSame(source, a.getDockingPane());
            fireDragEvent(dragged, DragEvent.DRAG_DONE, dragged, 5, 5);
        });
    }

    @Test
    public void leavingTheTitleEditorCommitsWithoutStealingFocusBack() {
        DockingPane pane = invoke(() -> {
            Dockable dockable = dockable("a");
            DockingContext context = context(dockable);
            DockingPane result = context.createPane();
            context.openDockable(result, "a", DockingPosition.CENTER);
            layout(result);
            Stage stage = (Stage) result.getScene().getWindow();
            stage.show();
            stage.requestFocus();
            return result;
        });
        try {
            waitForFxEvents();
            runFx(() -> {
                doubleClick(title(pane, "a"));
                TextField editor = titleEditor(pane);
                assertTrue(editor.isFocused());
                editor.setText("Committed on blur");
                pane.getActiveDockable().getContent().requestFocus();

                assertEquals("Committed on blur", pane.getActiveDockable().getTitle());
                assertNull(pane.lookup(".docking-tab-title-editor"));
                assertSame(pane.getActiveDockable().getContent(), pane.getScene().getFocusOwner());
            });
        } finally {
            runFx(() -> ((Stage) pane.getScene().getWindow()).close());
        }
    }

    @Test
    public void menuButtonTracksMenuItemVisibilityAndListChanges() {
        runFx(() -> {
            Dockable dockable = dockable("a");
            MenuItem first = new MenuItem("First");
            MenuItem second = new MenuItem("Second");
            first.setVisible(false);
            second.setVisible(false);
            dockable.getMenuItems().addAll(first, second);

            DockingTab tab = new DockingTab(context(dockable), dockable);
            MenuButton menu = (MenuButton) tab.lookup(".docking-tab-menu-button");
            assertFalse(menu.isVisible());
            assertFalse(menu.isManaged());

            StackPane root = new StackPane(tab);
            new Scene(root);
            first.setVisible(true);
            assertTrue(menu.isVisible());
            assertTrue(menu.isManaged());
            second.setVisible(true);
            first.setVisible(false);
            assertTrue(menu.isVisible());
            assertTrue(menu.isManaged());

            root.getChildren().clear();
            dockable.getMenuItems().remove(second);
            assertFalse(menu.isVisible());
            assertFalse(menu.isManaged());
            second.setVisible(false);
            second.setVisible(true);
            assertFalse(menu.isVisible());
            assertFalse(menu.isManaged());

            dockable.getMenuItems().add(second);
            assertTrue(menu.isVisible());
            assertTrue(menu.isManaged());
            root.getChildren().add(tab);
            assertEquals(List.of(first, second), menu.getItems());
            second.setVisible(false);
            assertFalse(menu.isVisible());
            assertFalse(menu.isManaged());
            dockable.getMenuItems().clear();
            assertFalse(menu.isVisible());
            assertFalse(menu.isManaged());
        });
    }

    @Test
    public void menuButtonTracksItemsAndPrecedesHelpWithoutSelectingOrClosingItsDockable() {
        runFx(() -> {
            Dockable first = dockable("a");
            first.setOnHelp(() -> {});
            DockingContext context = context(first, dockable("b"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            layout(pane);
            DockingTab header = (DockingTab) title(pane, "a");
            MenuButton menu = (MenuButton) header.lookup(".docking-tab-menu-button");
            assertFalse(menu.isVisible());
            assertFalse(menu.isManaged());

            AtomicInteger calls = new AtomicInteger();
            MenuItem action = new MenuItem("Inspect");
            action.setOnAction(event -> calls.incrementAndGet());
            MenuItem other = new MenuItem("Other");
            first.getMenuItems().addAll(action, other);
            assertTrue(menu.isVisible());
            assertTrue(menu.isManaged());
            assertEquals(List.of(action, other), menu.getItems());
            assertSame(header.lookup(".docking-tab-help-button"),
                    menu.getParent().getChildrenUnmodifiable().get(menu.getParent().getChildrenUnmodifiable().indexOf(menu) + 1));
            menu.getItems().get(0).fire();
            mouse(menu, MouseEvent.MOUSE_CLICKED, true);
            assertEquals(1, calls.get());
            assertEquals("b", pane.getActiveDockable().getId());
            assertEquals(2, context.getDockables().size());

            first.getMenuItems().setAll(other);
            assertEquals(List.of(other), menu.getItems());
            first.getMenuItems().clear();
            assertTrue(menu.getItems().isEmpty());
            assertFalse(menu.isVisible());
            assertFalse(menu.isManaged());
        });
    }

    @Test
    public void detachedMenuHeadersReleaseItemsAndStopObservingTheirList() {
        runFx(() -> {
            Dockable dockable = dockable("a");
            MenuItem action = new MenuItem("Inspect");
            dockable.getMenuItems().add(action);
            DockingContext context = context(dockable);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            layout(pane);
            MenuButton oldMenu = (MenuButton) title(pane, "a").lookup(".docking-tab-menu-button");
            context.setTabFactory(candidate -> new Label(candidate.getTitle()));
            assertTrue(oldMenu.getItems().isEmpty());
            assertNull(action.getParentPopup());
            dockable.getMenuItems().add(new MenuItem("New action"));
            assertTrue(oldMenu.getItems().isEmpty());

            context.setTabFactory(null);
            pane.applyCss();
            MenuButton restored = (MenuButton) title(pane, "a").lookup(".docking-tab-menu-button");
            assertEquals(dockable.getMenuItems(), restored.getItems());
        });
    }

    @Test
    public void helpButtonTracksCallbackChangesWithoutSelectingOrClosingItsDockable() {
        runFx(() -> {
            Dockable first = dockable("a");
            DockingContext context = context(first, dockable("b"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            layout(pane);
            Node header = title(pane, "a");
            Node unavailable = header.lookup(".docking-tab-help-button");
            assertTrue(unavailable == null || (!unavailable.isVisible() && !unavailable.isManaged()));
            AtomicInteger originalCalls = new AtomicInteger();
            first.onHelpProperty().set(originalCalls::incrementAndGet);
            Button help = (Button) header.lookup(".docking-tab-help-button");
            assertNotNull(help);
            assertTrue(help.isVisible());
            assertTrue(help.isManaged());
            List<Node> children = help.getParent().getChildrenUnmodifiable();
            assertSame(header.lookup(".docking-tab-close-button"), children.get(children.indexOf(help) + 1));
            help.fire();
            mouse(help, MouseEvent.MOUSE_CLICKED, true);
            assertEquals(1, originalCalls.get());
            assertEquals("b", pane.getActiveDockable().getId());
            assertEquals(2, context.getDockables().size());

            AtomicInteger replacementCalls = new AtomicInteger();
            first.setOnHelp(replacementCalls::incrementAndGet);
            help.fire();
            assertEquals(1, originalCalls.get());
            assertEquals(1, replacementCalls.get());
            first.setOnHelp(null);
            Node removed = header.lookup(".docking-tab-help-button");
            assertTrue(removed == null || (!removed.isVisible() && !removed.isManaged()));
            help.fire();
            assertEquals(1, replacementCalls.get());
        });
    }

    @Test
    public void helpButtonHasLocalizedTooltipAndTitleAwareAccessibleText() {
        runFx(() -> {
            Locale originalLocale = ResourceBundleManager.getLocale();
            try {
                ResourceBundleManager.setLocale(Locale.GERMAN);
                Dockable dockable = dockable("a");
                dockable.setOnHelp(() -> {});
                dockable.getMenuItems().add(new MenuItem("Inspect"));
                DockingTab tab = new DockingTab(context(dockable), dockable);
                Button help = (Button) tab.lookup(".docking-tab-help-button");
                MenuButton menu = (MenuButton) tab.lookup(".docking-tab-menu-button");
                assertEquals("Hilfe", help.getTooltip().getText());
                assertEquals("Hilfe zu Title a", help.getAccessibleText());
                assertEquals("Weitere Aktionen", menu.getTooltip().getText());
                assertEquals("Aktionen für Title a", menu.getAccessibleText());
                dockable.setTitle("Editor");
                assertEquals("Hilfe zu Editor", help.getAccessibleText());
                assertEquals("Aktionen für Editor", menu.getAccessibleText());
            } finally {
                ResourceBundleManager.setLocale(originalLocale);
            }
        });
    }

    @Test
    public void actionButtonsAreIconOnlyAcrossThemesAndTabStates() {
        runFx(() -> {
            Dockable dockable = dockable("a");
            dockable.setOnHelp(() -> {});
            dockable.getMenuItems().add(new MenuItem("Inspect"));
            DockingContext context = context(dockable, dockable("b"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            layout(pane);
            Scene scene = pane.getScene();
            scene.getStylesheets().add(getClass().getResource("docking-drag-theme.css").toExternalForm());
            for (boolean themed : List.of(false, true)) {
                if (themed) {
                    GemsFXAtlantaFX.applyTo(scene);
                }
                for (String selectedId : List.of("b", "a")) {
                    pane.selectDockable(selectedId);
                    Node tab = title(pane, "a");
                    Button close = (Button) tab.lookup(".docking-tab-close-button");
                    Button help = (Button) tab.lookup(".docking-tab-help-button");
                    MenuButton menu = (MenuButton) tab.lookup(".docking-tab-menu-button");
                    FontIcon icon = (FontIcon) help.getGraphic();
                    FontIcon menuIcon = (FontIcon) menu.getGraphic();
                    for (String state : List.of("normal", "hover", "armed", "showing")) {
                        for (ButtonBase button : List.of(close, help, menu)) {
                            button.pseudoClassStateChanged(PseudoClass.getPseudoClass("hover"), state.equals("hover"));
                            button.pseudoClassStateChanged(PseudoClass.getPseudoClass("armed"), state.equals("armed"));
                            button.pseudoClassStateChanged(PseudoClass.getPseudoClass("showing"), state.equals("showing"));
                        }
                        scene.getRoot().applyCss();
                        assertEquals(12, icon.getIconSize());
                        assertEquals(12, menuIcon.getIconSize());
                        assertEquals(0, ((Region) menu.lookup(".arrow-button")).prefWidth(-1), 0);
                        for (ButtonBase button : List.of(close, help, menu)) {
                            if (button.getBackground() != null) {
                                button.getBackground().getFills().forEach(fill ->
                                        assertEquals(Color.TRANSPARENT, fill.getFill()));
                            }
                        }
                        if (themed) {
                            Color expected = selectedId.equals("a") ? Color.WHITE : Color.LIME;
                            assertEquals(expected, icon.getIconColor());
                            assertEquals(expected, menuIcon.getIconColor());
                            Region closeIcon = (Region) close.getGraphic();
                            assertEquals(expected, closeIcon.getBackground().getFills().get(0).getFill());
                        }
                    }
                }
            }
        });
    }

    @Test
    public void focusingDockableContentOrHeaderActivatesItsDockable() {
        DockingPane pane = invoke(() -> {
            Dockable first = new Dockable("a", "A", new StackPane(new TextField()));
            Dockable second = new Dockable("b", "B", new StackPane(new TextField()));
            DockingContext context = context(first, second);
            DockingPane result = context.createPane();
            context.openDockable(result, "a", DockingPosition.CENTER);
            context.openDockable(result, "b", DockingPosition.RIGHT);
            layout(result);
            Stage stage = (Stage) result.getScene().getWindow();
            stage.show();
            stage.requestFocus();
            return result;
        });
        try {
            waitForFxEvents();
            runFx(() -> {
                TextField firstInput = (TextField) ((StackPane) pane.getDockables().get(0).getContent()).getChildren().get(0);
                firstInput.requestFocus();
                assertSame(firstInput, pane.getScene().getFocusOwner());
                assertEquals("a", pane.getActiveDockable().getId());

                Node secondHeader = title(pane, "b");
                secondHeader.requestFocus();
                assertSame(secondHeader, pane.getScene().getFocusOwner());
                assertEquals("b", pane.getActiveDockable().getId());
            });
        } finally {
            runFx(() -> ((Stage) pane.getScene().getWindow()).close());
        }
    }

    @Test
    public void clickingNonFocusableContentActivatesDockableAndMovesFocus() {
        DockingPane pane = invoke(() -> {
            Label clicked = new Label("Non-focusable content");
            clicked.setId("clicked-content");
            DockingContext context = context(
                    new Dockable("a", "A", new StackPane(clicked)),
                    new Dockable("b", "B", new TextField()));
            DockingPane result = context.createPane();
            context.openDockable(result, "a", DockingPosition.CENTER);
            context.openDockable(result, "b", DockingPosition.RIGHT);
            layout(result);
            Stage stage = (Stage) result.getScene().getWindow();
            stage.show();
            stage.requestFocus();
            return result;
        });
        try {
            waitForFxEvents();
            runFx(() -> {
                Node second = pane.getActiveDockable().getContent();
                second.requestFocus();
                assertSame(second, pane.getScene().getFocusOwner());
                Node content = pane.lookup("#clicked-content");
                AtomicInteger presses = new AtomicInteger();
                content.addEventHandler(MouseEvent.MOUSE_PRESSED, event -> presses.incrementAndGet());

                mouse(content, MouseEvent.MOUSE_PRESSED, true);

                assertEquals("a", pane.getActiveDockable().getId());
                assertSame(title(pane, "a"), pane.getScene().getFocusOwner());
                assertEquals(1, presses.get());
            });
        } finally {
            runFx(() -> ((Stage) pane.getScene().getWindow()).close());
        }
    }

    @Test
    public void clickingEmptyContentAreaActivatesItsSelectedDockable() {
        runFx(() -> {
            DockingContext context = context(dockable("a"), dockable("b"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.RIGHT);
            layout(pane);
            Node group = title(pane, "a").getParent().getParent();
            Node contentArea = group.lookup(".docking-tab-content");

            mouse(contentArea, MouseEvent.MOUSE_PRESSED, true);

            assertEquals("a", pane.getActiveDockable().getId());
        });
    }

    @Test
    public void clickingSelectedHeaderActionActivatesItsDockableWithoutConsumingTheClick() {
        runFx(() -> {
            Dockable first = dockable("a");
            first.setOnHelp(() -> {});
            DockingContext context = context(first, dockable("b"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.RIGHT);
            layout(pane);
            Node help = title(pane, "a").lookup(".docking-tab-help-button");
            AtomicInteger clicks = new AtomicInteger();
            help.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> clicks.incrementAndGet());

            mouse(help, MouseEvent.MOUSE_CLICKED, true);

            assertEquals("a", pane.getActiveDockable().getId());
            assertEquals(1, clicks.get());
        });
    }

    @Test
    public void selectedHeaderActionObservesItsDockableAsActive() {
        runFx(() -> {
            Dockable first = dockable("a");
            DockingContext context = context(first, dockable("b"));
            DockingPane pane = context.createPane();
            AtomicReference<Dockable> activeDuringHelp = new AtomicReference<>();
            first.setOnHelp(() -> activeDuringHelp.set(pane.getActiveDockable()));
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.RIGHT);
            layout(pane);
            Node help = title(pane, "a").lookup(".docking-tab-help-button");

            mouse(help, MouseEvent.MOUSE_PRESSED, true);
            mouse(help, MouseEvent.MOUSE_RELEASED, true);

            assertSame(first, activeDuringHelp.get());
        });
    }

    @Test
    public void clickingTabGroupBackgroundActivatesItsSelectedDockable() {
        runFx(() -> {
            DockingContext context = context(dockable("a"), dockable("b"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.RIGHT);
            layout(pane);
            Node group = title(pane, "a").getParent().getParent();

            mouse(group, MouseEvent.MOUSE_CLICKED, true);

            assertEquals("a", pane.getActiveDockable().getId());
        });
    }

    @Test
    public void activatingAnotherDockableMovesFocusIntoItsContent() {
        DockingPane pane = invoke(() -> {
            Dockable first = new Dockable("a", "A", new StackPane(new TextField()));
            Dockable second = new Dockable("b", "B", new StackPane(new TextField()));
            DockingContext context = context(first, second);
            DockingPane result = context.createPane();
            context.openDockable(result, "a", DockingPosition.CENTER);
            context.openDockable(result, "b", DockingPosition.RIGHT);
            layout(result);
            Stage stage = (Stage) result.getScene().getWindow();
            stage.show();
            stage.requestFocus();
            return result;
        });
        try {
            waitForFxEvents();
            runFx(() -> {
                TextField firstInput = (TextField) ((StackPane) pane.getDockables().get(0).getContent()).getChildren().get(0);
                TextField secondInput = (TextField) ((StackPane) pane.getDockables().get(1).getContent()).getChildren().get(0);
                pane.selectDockable("a");
                firstInput.requestFocus();
                assertSame(firstInput, pane.getScene().getFocusOwner());
                pane.selectDockable("b");
                assertSame(secondInput, pane.getScene().getFocusOwner());
                assertEquals("b", pane.getActiveDockable().getId());
            });
        } finally {
            runFx(() -> ((Stage) pane.getScene().getWindow()).close());
        }
    }

    @Test
    public void activatingAnotherTabMovesFocusFromRemovedContent() {
        DockingPane pane = invoke(() -> {
            DockingContext context = context(
                    new Dockable("a", "A", new StackPane(new TextField())),
                    new Dockable("b", "B", new StackPane(new TextField())));
            DockingPane result = context.createPane();
            context.openDockable(result, "a", DockingPosition.CENTER);
            context.openDockable(result, "b", DockingPosition.CENTER);
            result.selectDockable("a");
            layout(result);
            Stage stage = (Stage) result.getScene().getWindow();
            stage.show();
            stage.requestFocus();
            return result;
        });
        try {
            waitForFxEvents();
            runFx(() -> {
                TextField first = (TextField) ((StackPane) pane.getDockables().get(0).getContent()).getChildren().get(0);
                TextField second = (TextField) ((StackPane) pane.getDockables().get(1).getContent()).getChildren().get(0);
                first.requestFocus();
                assertSame(first, pane.getScene().getFocusOwner());
                pane.selectDockable("b");
                assertEquals("b", pane.getActiveDockable().getId());
                assertSame(second, pane.getScene().getFocusOwner());
            });
        } finally {
            runFx(() -> ((Stage) pane.getScene().getWindow()).close());
        }
    }

    @Test
    public void closingTheFocusedLoneTabMovesFocusIntoTheNewlyActiveDockable() {
        DockingPane pane = invoke(() -> {
            DockingContext context = context(
                    new Dockable("a", "A", new StackPane(new TextField())),
                    new Dockable("b", "B", new StackPane(new TextField())));
            DockingPane result = context.createPane();
            context.openDockable(result, "a", DockingPosition.CENTER);
            context.openDockable(result, "b", DockingPosition.RIGHT);
            layout(result);
            Stage stage = (Stage) result.getScene().getWindow();
            stage.show();
            stage.requestFocus();
            return result;
        });
        try {
            waitForFxEvents();
            runFx(() -> {
                Dockable closing = pane.getDockables().get(1);
                TextField remaining = (TextField) ((StackPane) pane.getDockables().get(0).getContent()).getChildren().get(0);
                ((StackPane) closing.getContent()).getChildren().get(0).requestFocus();
                assertEquals("b", pane.getActiveDockable().getId());

                assertTrue(pane.getDockingContext().requestCloseDockable(closing));

                assertEquals("a", pane.getActiveDockable().getId());
                assertSame(remaining, pane.getScene().getFocusOwner());
            });
        } finally {
            runFx(() -> ((Stage) pane.getScene().getWindow()).close());
        }
    }

    @Test
    public void closingTheFocusedTabMovesFocusIntoItsNeighbourTab() {
        DockingPane pane = invoke(() -> {
            DockingContext context = context(
                    new Dockable("a", "A", new StackPane(new TextField())),
                    new Dockable("b", "B", new StackPane(new TextField())));
            DockingPane result = context.createPane();
            context.openDockable(result, "a", DockingPosition.CENTER);
            context.openDockable(result, "b", DockingPosition.CENTER);
            layout(result);
            Stage stage = (Stage) result.getScene().getWindow();
            stage.show();
            stage.requestFocus();
            return result;
        });
        try {
            waitForFxEvents();
            runFx(() -> {
                Dockable closing = pane.getDockables().get(1);
                TextField remaining = (TextField) ((StackPane) pane.getDockables().get(0).getContent()).getChildren().get(0);
                ((StackPane) closing.getContent()).getChildren().get(0).requestFocus();
                assertEquals("b", pane.getActiveDockable().getId());

                assertTrue(pane.getDockingContext().requestCloseDockable(closing));

                assertEquals("a", pane.getActiveDockable().getId());
                assertSame(remaining, pane.getScene().getFocusOwner());
            });
        } finally {
            runFx(() -> ((Stage) pane.getScene().getWindow()).close());
        }
    }

    @Test
    public void activationTakesFocusFromOutsideThePaneAndFallsBackToTheTabHeader() {
        DockingPane pane = invoke(() -> {
            DockingContext context = context(
                    new Dockable("a", "A", new TextField()),
                    new Dockable("b", "B", new Label("No focusable content")));
            DockingPane result = context.createPane();
            context.openDockable(result, "a", DockingPosition.CENTER);
            context.openDockable(result, "b", DockingPosition.RIGHT);
            layout(result);
            Button outside = new Button("Outside");
            outside.setId("outside");
            ((StackPane) result.getParent()).getChildren().add(outside);
            Stage stage = (Stage) result.getScene().getWindow();
            stage.show();
            stage.requestFocus();
            return result;
        });
        try {
            waitForFxEvents();
            runFx(() -> {
                Node outside = pane.getScene().lookup("#outside");
                outside.requestFocus();
                assertSame(outside, pane.getScene().getFocusOwner());
                pane.selectDockable("a");
                assertSame(pane.getActiveDockable().getContent(), pane.getScene().getFocusOwner());

                outside.requestFocus();
                pane.selectDockable("b");
                assertEquals("b", pane.getActiveDockable().getId());
                assertSame(title(pane, "b"), pane.getScene().getFocusOwner());
            });
        } finally {
            runFx(() -> ((Stage) pane.getScene().getWindow()).close());
        }
    }

    @Test
    public void openingDockableMovesFocusAfterStructuralRebuild() {
        DockingPane pane = invoke(() -> {
            DockingContext context = new DockingContext(
                    (creationPane, id) -> Optional.of(new Dockable(id, id, new StackPane(new TextField()))),
                    floating -> new Stage());
            DockingPane result = context.createPane();
            context.openDockable(result, "a", DockingPosition.CENTER);
            context.openDockable(result, "b", DockingPosition.RIGHT);
            layout(result);
            Stage stage = (Stage) result.getScene().getWindow();
            stage.show();
            stage.requestFocus();
            return result;
        });
        try {
            waitForFxEvents();
            runFx(() -> {
                pane.selectDockable("a");
                TextField first = (TextField) ((StackPane) pane.getActiveDockable().getContent()).getChildren().get(0);
                first.requestFocus();
                assertSame(first, pane.getScene().getFocusOwner());
                pane.getDockingContext().openDockable(pane, "c", DockingPosition.RIGHT);
            });
            waitForFxEvents();
            runFx(() -> {
                assertEquals("c", pane.getActiveDockable().getId());
                TextField third = (TextField) ((StackPane) pane.getActiveDockable().getContent()).getChildren().get(0);
                assertSame(third, pane.getScene().getFocusOwner());
            });
        } finally {
            runFx(() -> ((Stage) pane.getScene().getWindow()).close());
        }
    }

    @Test
    public void openingDockableTransfersFocusFromReplacedTabHeader() {
        DockingPane pane = invoke(() -> {
            DockingContext context = new DockingContext(
                    (creationPane, id) -> Optional.of(new Dockable(id, id, new StackPane(new TextField()))),
                    floating -> new Stage());
            DockingPane result = context.createPane();
            context.openDockable(result, "a", DockingPosition.CENTER);
            context.openDockable(result, "b", DockingPosition.RIGHT);
            layout(result);
            Stage stage = (Stage) result.getScene().getWindow();
            stage.show();
            stage.requestFocus();
            return result;
        });
        try {
            waitForFxEvents();
            runFx(() -> {
                Node header = title(pane, "a");
                header.requestFocus();
                assertSame(header, pane.getScene().getFocusOwner());
                pane.getDockingContext().openDockable(pane, "c", DockingPosition.RIGHT);
            });
            waitForFxEvents();
            runFx(() -> {
                assertEquals("c", pane.getActiveDockable().getId());
                TextField third = (TextField) ((StackPane) pane.getActiveDockable().getContent()).getChildren().get(0);
                assertSame(third, pane.getScene().getFocusOwner());
            });
        } finally {
            runFx(() -> ((Stage) pane.getScene().getWindow()).close());
        }
    }

    @Test
    public void rebuildingOuterPaneDoesNotReplaceNestedPaneHeaderFocus() {
        DockingPane outer = invoke(() -> {
            DockingContext innerContext = context(new Dockable("a", "Inner A", new TextField()));
            DockingPane inner = innerContext.createPane();
            innerContext.openDockable(inner, "a", DockingPosition.CENTER);
            DockingContext outerContext = context(
                    new Dockable("a", "Outer A", inner),
                    new Dockable("b", "Outer B", new TextField()));
            DockingPane result = outerContext.createPane();
            outerContext.openDockable(result, "a", DockingPosition.CENTER);
            layout(result);
            Stage stage = (Stage) result.getScene().getWindow();
            stage.show();
            stage.requestFocus();
            return result;
        });
        try {
            waitForFxEvents();
            runFx(() -> {
                DockingPane inner = (DockingPane) outer.getActiveDockable().getContent();
                Node innerHeader = title(inner, "a");
                innerHeader.requestFocus();
                assertSame(innerHeader, outer.getScene().getFocusOwner());
                outer.getDockingContext().setTabFactory(dockable -> new Label(dockable.getTitle()));
                assertSame(innerHeader, outer.getScene().getFocusOwner());
            });
        } finally {
            runFx(() -> ((Stage) outer.getScene().getWindow()).close());
        }
    }

    @Test
    public void focusSynchronizationFollowsPaneToAnotherScene() {
        DockingPane pane = invoke(() -> {
            DockingContext context = context(
                    new Dockable("a", "A", new TextField()),
                    new Dockable("b", "B", new TextField()));
            DockingPane result = context.createPane();
            context.openDockable(result, "a", DockingPosition.CENTER);
            context.openDockable(result, "b", DockingPosition.RIGHT);
            layout(result);
            ((Stage) result.getScene().getWindow()).show();
            return result;
        });
        Stage original = invoke(() -> (Stage) pane.getScene().getWindow());
        Stage moved = invoke(() -> {
            ((StackPane) pane.getParent()).getChildren().remove(pane);
            Stage stage = new Stage();
            stage.setScene(new Scene(new StackPane(pane), 600, 400));
            stage.show();
            stage.requestFocus();
            return stage;
        });
        try {
            waitForFxEvents();
            runFx(() -> {
                pane.getDockables().get(0).getContent().requestFocus();
                assertSame(pane.getDockables().get(0).getContent(), pane.getScene().getFocusOwner());
                assertEquals("a", pane.getActiveDockable().getId());
                pane.selectDockable("b");
                assertSame(pane.getDockables().get(1).getContent(), pane.getScene().getFocusOwner());
            });
        } finally {
            runFx(() -> {
                moved.close();
                original.close();
            });
        }
    }

    @Test
    public void floatingPaneSynchronizesFocusWithItsActiveDockable() {
        DockingPane floating = invoke(() -> {
            DockingContext context = new DockingContext(
                    (creationPane, id) -> Optional.of(new Dockable(id, id, new TextField())),
                    pane -> {
                        Stage stage = new Stage();
                        stage.setScene(new Scene(new StackPane(pane), 600, 400));
                        return stage;
                    });
            DockingPane host = context.createPane();
            context.openDockable(host, "a", DockingPosition.CENTER);
            context.openDockable(host, "b", DockingPosition.CENTER);
            DockingPane result = context.floatTabGroup("a", 0, 0);
            result.moveDockable("b", "a", DockingPosition.RIGHT);
            Stage stage = (Stage) result.getScene().getWindow();
            result.applyCss();
            result.layout();
            stage.requestFocus();
            return result;
        });
        try {
            waitForFxEvents();
            runFx(() -> {
                floating.getDockables().get(0).getContent().requestFocus();
                assertSame(floating.getDockables().get(0).getContent(), floating.getScene().getFocusOwner());
                assertEquals("a", floating.getActiveDockable().getId());
                floating.selectDockable("b");
                assertSame(floating.getDockables().get(1).getContent(), floating.getScene().getFocusOwner());
            });
        } finally {
            runFx(() -> ((Stage) floating.getScene().getWindow()).close());
        }
    }

    @Test
    public void activeTabGroupFollowsActiveDockableWithoutRequiringFocusOrASelectionChange() {
        runFx(() -> {
            PseudoClass active = PseudoClass.getPseudoClass("active");
            DockingContext context = context(dockable("a"), dockable("b"), dockable("c"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            context.openDockable(pane, "c", DockingPosition.RIGHT);
            layout(pane);

            Node firstGroup = title(pane, "b").getParent().getParent();
            Node secondGroup = title(pane, "c").getParent().getParent();
            assertFalse(firstGroup.getPseudoClassStates().contains(active));
            assertTrue(secondGroup.getPseudoClassStates().contains(active));

            pane.selectDockable("b");
            assertTrue(firstGroup.getPseudoClassStates().contains(active));
            assertFalse(secondGroup.getPseudoClassStates().contains(active));
            pane.selectDockable("a");
            assertTrue(firstGroup.getPseudoClassStates().contains(active));
            assertFalse(secondGroup.getPseudoClassStates().contains(active));

            pane.updateDividerPositions(List.of(), List.of(0.6));
            pane.applyCss();
            pane.layout();
            firstGroup = title(pane, "a").getParent().getParent();
            secondGroup = title(pane, "c").getParent().getParent();
            assertTrue(firstGroup.getPseudoClassStates().contains(active));
            assertFalse(secondGroup.getPseudoClassStates().contains(active));

            assertTrue(context.requestCloseDockable(pane.getActiveDockable()));
            pane.applyCss();
            pane.layout();
            assertNotNull(pane.getActiveDockable());
            Node activeGroup = title(pane, pane.getActiveDockable().getId()).getParent().getParent();
            assertTrue(activeGroup.getPseudoClassStates().contains(active));
            for (Dockable dockable : List.copyOf(context.getDockables())) {
                assertTrue(context.requestCloseDockable(dockable));
            }
            assertNull(pane.getActiveDockable());
            assertTrue(pane.lookupAll(".docking-tab-pane").isEmpty());
        });
    }

    @Test
    public void activeTabUsesAccentInDefaultAndAtlantaStyles() {
        runFx(() -> {
            for (boolean atlanta : List.of(false, true)) {
                DockingContext context = context(dockable("a"), dockable("b"));
                DockingPane pane = context.createPane();
                context.openDockable(pane, "a", DockingPosition.CENTER);
                context.openDockable(pane, "b", DockingPosition.RIGHT);
                layout(pane);
                Scene scene = pane.getScene();
                scene.getRoot().setStyle("-fx-accent: #12ab34; -fx-control-inner-background: #654321;"
                        + " -color-accent-emphasis: #12ab34; -color-bg-default: #654321;"
                        + " -color-neutral-emphasis: #654321; -color-neutral-emphasis-plus: #123456;");
                if (atlanta) {
                    GemsFXAtlantaFX.applyTo(scene);
                }
                for (String id : List.of("a", "b")) {
                    pane.selectDockable(id);
                    scene.getRoot().applyCss();
                    Region activeTitle = (Region) title(pane, id);
                    Region otherTitle = (Region) title(pane, id.equals("a") ? "b" : "a");
                    assertEquals(Color.web("#12ab34"), activeTitle.getBackground().getFills().get(0).getFill());
                    assertEquals(Color.web("#654321"), otherTitle.getBackground().getFills().get(0).getFill());
                }
            }
        });
    }

    @Test
    public void tabSelectionUsesPseudoClassForDefaultAndCustomHeaders() {
        runFx(() -> {
            PseudoClass selected = PseudoClass.getPseudoClass("selected");
            for (boolean custom : List.of(false, true)) {
                DockingContext context = context(dockable("a"), dockable("b"));
                if (custom) {
                    context.setTabFactory(dockable -> new Label(dockable.getTitle()));
                }
                DockingPane pane = context.createPane();
                context.openDockable(pane, "a", DockingPosition.CENTER);
                context.openDockable(pane, "b", DockingPosition.CENTER);
                layout(pane);

                Node first = title(pane, "a");
                Node second = title(pane, "b");
                assertFalse(first.getPseudoClassStates().contains(selected));
                assertTrue(second.getPseudoClassStates().contains(selected));
                assertFalse(first.getStyleClass().contains("selected"));
                assertFalse(second.getStyleClass().contains("selected"));

                pane.selectDockable("a");
                assertSame(first, title(pane, "a"));
                assertSame(second, title(pane, "b"));
                assertTrue(first.getPseudoClassStates().contains(selected));
                assertFalse(second.getPseudoClassStates().contains(selected));
                assertFalse(first.getStyleClass().contains("selected"));
                assertFalse(second.getStyleClass().contains("selected"));
            }
        });
    }

    @Test
    public void customTabHeadersKeepSelectionKeyboardActionsAndAccessibility() {
        runFx(() -> {
            Dockable first = dockable("a");
            DockingContext context = context(first, dockable("b"));
            context.setTabFactory(dockable -> new Label("Custom " + dockable.getTitle()));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            layout(pane);

            Label header = (Label) title(pane, "a");
            assertEquals("Custom Title a", header.getText());
            assertTrue(header.getWidth() > 0);
            assertEquals(javafx.scene.AccessibleRole.TAB_ITEM, header.getAccessibleRole());
            first.setTitle("Renamed");
            assertEquals("Renamed", header.getAccessibleText());
            mouse(header, MouseEvent.MOUSE_CLICKED, true);
            assertSame(first, pane.getActiveDockable());
            assertSame(header, title(pane, "a"));
            assertSame(pane.lookup(".docking-tab-content"), first.getContent().getParent());
            assertTrue(title(pane, "a").getPseudoClassStates().contains(PseudoClass.getPseudoClass("selected")));
            press(title(pane, "a"), KeyCode.RIGHT);
            assertEquals("b", pane.getActiveDockable().getId());
            assertSame(header, title(pane, "a"));
            assertFalse(header.getPseudoClassStates().contains(PseudoClass.getPseudoClass("selected")));
            assertNull(first.getContent().getParent());
            press(title(pane, "a"), KeyCode.DELETE);
            assertEquals(List.of("b"), ((DockingLayoutNode.Tabs) pane.getLayoutRoot()).getDockableIds());
        });
    }

    @Test
    public void changingTabFactoryRefreshesMainAndFloatingPanesAndCanRestoreDefaultTabs() {
        runFx(() -> {
            DockingContext context = context(dockable("a"), dockable("b"));
            DockingPane main = context.createPane();
            context.openDockable(main, "a", DockingPosition.CENTER);
            context.openDockable(main, "b", DockingPosition.CENTER);
            layout(main);
            DockingPane floating = context.floatDockable("b", 100, 100);
            Stage stage = (Stage) floating.getScene().getWindow();
            try {
                floating.applyCss();
                assertTrue(title(main, "a") instanceof DockingTab);
                assertTrue(title(floating, "b") instanceof DockingTab);
                Node oldHeader = title(main, "a");
                context.tabFactoryProperty().set(dockable -> {
                    StackPane custom = new StackPane(new Label("Custom " + dockable.getId()));
                    custom.getStyleClass().add("docking-tab-title");
                    return custom;
                });
                assertTrue(title(main, "a") instanceof StackPane);
                assertTrue(title(floating, "b") instanceof StackPane);
                assertNotSame(oldHeader, title(main, "a"));

                context.setTabFactory(null);
                assertTrue(title(main, "a") instanceof DockingTab);
                assertTrue(title(floating, "b") instanceof DockingTab);
                assertNotNull(title(main, "a").lookup(".docking-tab-close-button"));
            } finally {
                stage.close();
            }
        });
    }

    private static MenuItem groupMenuItem(DockingPane pane, String dockableId, String styleClass) {
        MenuButton menu = (MenuButton) title(pane, dockableId).getParent().lookup(".docking-tab-pane-menu-button");
        assertNotNull("Each tab group must have a default actions menu", menu);
        assertTrue(menu instanceof DockingTabPaneHeader);
        assertNotNull("The menu needs an accessible label", menu.getAccessibleText());
        assertTrue("The menu must have a down-arrow icon", menu.getGraphic() instanceof FontIcon);
        return menu.getItems().stream().filter(item -> item.getStyleClass().contains(styleClass))
                .findFirst().orElseThrow(AssertionError::new);
    }

    @Test
    public void defaultGroupHeaderSupportsAdditionalActionsInCustomFactory() {
        runFx(() -> {
            DockingContext context = context(dockable("a"));
            context.setTabPaneHeaderFactory((pane, dockables) -> {
                DockingTabPaneHeader header = new DockingTabPaneHeader(pane, dockables);
                header.getItems().add(new MenuItem("Additional action"));
                return header;
            });
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            layout(pane);

            DockingTabPaneHeader header = (DockingTabPaneHeader) pane.lookup(".docking-tab-pane-menu-button");
            assertNotNull(header);
            assertTrue(header.getItems().stream().anyMatch(item -> "Additional action".equals(item.getText())));
            groupMenuItem(pane, "a", "docking-group-maximize").fire();
            assertNotNull(pane.getMaximizedDockable());
        });
    }

    @Test
    public void defaultGroupMenuClosesOnlyPermittedDockablesInItsGroup() {
        runFx(() -> {
            Dockable a = dockable("a");
            Dockable b = dockable("b");
            Dockable c = dockable("c");
            Dockable d = dockable("d");
            b.setCloseable(false);
            d.setOnCloseRequest(() -> false);
            DockingContext context = context(a, b, c, d);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            context.openDockable(pane, "d", DockingPosition.CENTER);
            context.openDockable(pane, "c", DockingPosition.RIGHT);
            layout(pane);

            groupMenuItem(pane, "a", "docking-group-close-all").fire();
            assertNull(a.getDockingPane());
            assertSame(pane, b.getDockingPane());
            assertSame(pane, c.getDockingPane());
            assertSame(pane, d.getDockingPane());
        });
    }

    @Test
    public void defaultGroupMenuFloatsTheGroupOnlyWhenFloatingIsEnabled() {
        runFx(() -> {
            Dockable a = dockable("a");
            Dockable b = dockable("b");
            Dockable c = dockable("c");
            DockingContext context = context(a, b, c);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            context.openDockable(pane, "c", DockingPosition.RIGHT);
            pane.selectDockable("a");
            layout(pane);
            MenuItem floatItem = groupMenuItem(pane, "a", "docking-group-float");
            context.setFloatingEnabled(false);
            assertFalse(floatItem.isVisible());
            floatItem.fire();
            assertSame(pane, a.getDockingPane());
            context.setFloatingEnabled(true);
            assertTrue(floatItem.isVisible());
            floatItem.fire();

            DockingPane floating = a.getDockingPane();
            try {
                assertNotSame(pane, floating);
                assertSame(floating, b.getDockingPane());
                assertSame(pane, c.getDockingPane());
                DockingLayoutNode.Tabs group = (DockingLayoutNode.Tabs) floating.getLayoutRoot();
                assertEquals(List.of("a", "b"), group.getDockableIds());
                assertEquals("a", group.getSelectedId());
            } finally {
                ((Stage) floating.getScene().getWindow()).close();
            }
        });
    }

    @Test
    public void defaultGroupMenuFloatsItsSelectedTabInternallyWhenAnotherGroupIsActive() {
        runFx(() -> {
            Dockable a = dockable("a");
            Dockable b = dockable("b");
            Dockable c = dockable("c");
            DockingContext context = context(a, b, c);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            context.openDockable(pane, "c", DockingPosition.RIGHT);
            context.setFloatingEnabled(false);
            layout(pane);

            groupMenuItem(pane, "a", "docking-tab-float-internally").fire();

            assertEquals(List.of("b"), pane.getFloatingGroups().get(0).getTabs().getDockableIds());
            assertFalse(pane.isDockableFloating("a"));
            assertFalse(pane.isDockableFloating("c"));
            assertSame(pane, b.getDockingPane());
        });
    }

    @Test
    public void defaultGroupMenuFloatsAndRedocksInternallyInItsOwnPane() {
        runFx(() -> {
            for (boolean externalWindow : new boolean[]{false, true}) {
                Dockable a = dockable("a");
                Dockable b = dockable("b");
                Dockable c = dockable("c");
                DockingContext context = context(a, b, c);
                DockingPane main = context.createPane();
                context.openDockable(main, "a", DockingPosition.CENTER);
                context.openDockable(main, "b", DockingPosition.CENTER);
                context.openDockable(main, "c", DockingPosition.RIGHT);
                DockingPane pane = externalWindow ? context.floatTabGroup("a", 100, 100) : main;
                Stage stage = externalWindow ? (Stage) pane.getScene().getWindow() : null;
                try {
                    if (externalWindow) {
                        pane.getScene().getRoot().applyCss();
                        pane.getScene().getRoot().layout();
                    } else {
                        layout(pane);
                    }
                    groupMenuItem(pane, "a", "docking-group-float-internally").fire();
                    pane.applyCss();
                    pane.layout();
                    assertEquals(List.of("a", "b"), pane.getFloatingGroups().get(0).getTabs().getDockableIds());
                    assertEquals("b", pane.getFloatingGroups().get(0).getTabs().getSelectedId());
                    MenuButton floatingMenu = (MenuButton) pane.lookup(".docking-floating-frame")
                            .lookup(".docking-tab-pane-menu-button");
                    assertTrue(floatingMenu.getItems().stream()
                            .anyMatch(item -> item.getStyleClass().contains("docking-group-float")));
                    assertFalse(floatingMenu.getItems().stream().anyMatch(item ->
                            item.getStyleClass().contains("docking-group-maximize")
                                    || item.getStyleClass().contains("docking-tab-float-internally")
                                    || item.getStyleClass().contains("docking-group-float-internally")));

                    groupMenuItem(pane, "a", "docking-group-dock").fire();
                    pane.applyCss();
                    pane.layout();
                    assertTrue(pane.getFloatingGroups().isEmpty());
                    assertSame(pane, a.getDockingPane());
                    assertSame(pane, b.getDockingPane());
                    assertSame(main, c.getDockingPane());
                    assertTrue(context.getSelectionModel().isSelected(b));
                    assertTrue(groupMenuItem(pane, "a", "docking-group-float-internally").isVisible());
                    assertTrue(groupMenuItem(pane, "a", "docking-group-maximize").isVisible());
                } finally {
                    if (stage != null) {
                        stage.close();
                    }
                }
            }
        });
    }

    @Test
    public void defaultGroupMenuMaximizesAndRestoresTheSelectedGroup() {
        runFx(() -> {
            Dockable a = dockable("a");
            Dockable b = dockable("b");
            Dockable c = dockable("c");
            DockingContext context = context(a, b, c);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            context.openDockable(pane, "c", DockingPosition.RIGHT);
            layout(pane);

            MenuItem maximize = groupMenuItem(pane, "a", "docking-group-maximize");
            String maximizeText = maximize.getText();
            maximize.fire();
            assertSame(b, pane.getMaximizedDockable());
            assertNotNull(pane.lookup(".docking-maximized-overlay"));
            MenuItem restore = groupMenuItem(pane, "a", "docking-group-maximize");
            assertNotEquals(maximizeText, restore.getText());
            restore.fire();
            assertNull(pane.getMaximizedDockable());
            assertNull(pane.lookup(".docking-maximized-overlay"));
        });
    }

    @Test
    public void headerFactoryCreatesStyledActionsForEachTabGroup() {
        runFx(() -> {
            Dockable a = dockable("a");
            Dockable b = dockable("b");
            Dockable c = dockable("c");
            DockingContext context = context(a, b, c);
            DockingPane pane = context.createPane();
            List<List<Dockable>> groups = new ArrayList<>();
            context.setTabPaneHeaderFactory((owner, dockables) -> {
                assertSame(pane, owner);
                groups.add(dockables);
                Label action = new Label("Actions");
                action.setId("actions-" + dockables.get(0).getId());
                return action;
            });
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            context.openDockable(pane, "c", DockingPosition.RIGHT);
            layout(pane);

            assertTrue(groups.contains(List.of(a, b)));
            assertTrue(groups.contains(List.of(c)));
            assertThrows(UnsupportedOperationException.class, () -> groups.get(0).add(c));
            List<Dockable> originalGroup = groups.stream()
                    .filter(group -> group.equals(List.of(a, b))).findFirst().orElseThrow();
            Label action = (Label) pane.lookup("#actions-a");
            assertNotNull(action);
            StackPane wrapper = (StackPane) action.getParent();
            assertTrue(wrapper.getStyleClass().contains("docking-tab"));
            assertFalse(wrapper.getPseudoClassStates().contains(PseudoClass.getPseudoClass("selected")));
            Region tab = (Region) title(pane, "a");
            assertEquals(tab.getBackground(), wrapper.getBackground());
            assertEquals(tab.getBorder().getStrokes().get(0).getBottomStroke(),
                    wrapper.getBorder().getStrokes().get(0).getBottomStroke());
            assertEquals(tab.getPadding().getTop(), wrapper.getPadding().getTop(), 0.01);
            assertEquals(tab.getPadding().getBottom(), wrapper.getPadding().getBottom(), 0.01);
            Node strip = wrapper.getParent();
            assertEquals(strip.localToScene(strip.getBoundsInLocal()).getMaxX(),
                    wrapper.localToScene(wrapper.getBoundsInLocal()).getMaxX(), 1);
            shiftDoubleClick(action);
            assertNull(pane.getMaximizedDockable());
            pane.selectDockable("a");
            assertFalse(wrapper.getPseudoClassStates().contains(PseudoClass.getPseudoClass("selected")));
            assertSame(a, pane.getActiveDockable());
            assertTrue(context.requestCloseDockable(b));
            assertTrue(groups.contains(List.of(a)));
            assertEquals(List.of(a, b), originalGroup);
        });
    }

    @Test
    public void headerAccessoryIsCenteredWithBorderOnItsLeftInBothThemes() {
        runFx(() -> {
            DockingContext context = context(dockable("a"), dockable("b"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            layout(pane);
            Scene scene = pane.getScene();
            scene.getRoot().setStyle("-fx-box-border: #123456; -color-border-muted: #123456;"
                    + " -color-neutral-emphasis-plus: #123456;");

            for (boolean atlanta : List.of(false, true)) {
                if (atlanta) {
                    GemsFXAtlantaFX.applyTo(scene);
                }
                scene.getRoot().applyCss();
                scene.getRoot().layout();
                StackPane wrapper = (StackPane) pane.lookup(".docking-tab-pane-actions");
                MenuButton menu = (MenuButton) wrapper.getChildren().get(0);
                Bounds wrapperBounds = wrapper.localToScene(wrapper.getBoundsInLocal());
                Node icon = menu.getGraphic();
                Bounds iconBounds = icon.localToScene(icon.getBoundsInLocal());
                assertEquals(wrapper.getPadding().getLeft(), wrapper.getPadding().getRight(), 0.01);
                assertEquals((wrapperBounds.getMinX() + wrapperBounds.getMaxX()) / 2,
                        (iconBounds.getMinX() + iconBounds.getMaxX()) / 2, 1);
                var border = wrapper.getBorder().getStrokes().get(0);
                assertTrue(border.getWidths().getLeft() > 0);
                assertEquals(0, border.getWidths().getRight(), 0.01);
                assertNotEquals(Color.TRANSPARENT, border.getLeftStroke());
                assertEquals(Color.TRANSPARENT, border.getRightStroke());
            }
        });
    }

    @Test
    public void changingHeaderFactoryRefreshesExistingPanesAndHandlesNull() {
        runFx(() -> {
            DockingContext context = context(dockable("a"), dockable("b"));
            DockingPane main = context.createPane();
            context.openDockable(main, "a", DockingPosition.CENTER);
            context.openDockable(main, "b", DockingPosition.CENTER);
            layout(main);
            DockingPane floating = context.floatDockable("b", 100, 100);
            Stage stage = (Stage) floating.getScene().getWindow();
            try {
                floating.applyCss();
                context.setTabPaneHeaderFactory((pane, dockables) -> {
                    Label action = new Label(dockables.get(0).getId());
                    action.getStyleClass().add("group-actions");
                    return action;
                });
                assertNotNull(main.lookup(".group-actions"));
                assertNotNull(floating.lookup(".group-actions"));
                context.setTabPaneHeaderFactory((pane, dockables) -> null);
                assertNull(main.lookup(".group-actions"));
                assertNull(floating.lookup(".group-actions"));
                context.setTabPaneHeaderFactory(null);
                assertNotNull(title(main, "a"));
                assertNotNull(title(floating, "b"));
            } finally {
                stage.close();
            }
        });
    }

    @Test
    public void disposedSkinStopsObservingHeaderFactoryChanges() {
        runFx(() -> {
            DockingContext context = context(dockable("a"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            layout(pane);
            pane.setSkin(null);
            AtomicInteger calls = new AtomicInteger();
            context.setTabPaneHeaderFactory((owner, dockables) -> {
                calls.incrementAndGet();
                return new Label("Actions");
            });
            assertEquals(0, calls.get());
        });
    }

    @Test
    public void disposedSkinStopsObservingTabFactoryChanges() {
        runFx(() -> {
            DockingContext context = context(dockable("a"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            layout(pane);
            pane.setSkin(null);
            AtomicInteger calls = new AtomicInteger();
            context.setTabFactory(dockable -> {
                calls.incrementAndGet();
                return new Label(dockable.getTitle());
            });
            assertEquals(0, calls.get());
        });
    }

    @Test
    public void tabFactoryRejectsNullAndReusedHeaders() {
        runFx(() -> {
            DockingContext missing = context(dockable("a"));
            missing.setTabFactory(dockable -> null);
            DockingPane missingPane = missing.createPane();
            missing.openDockable(missingPane, "a", DockingPosition.CENTER);
            assertThrows(NullPointerException.class, () -> new DockingPaneSkin(missingPane));

            DockingContext reused = context(dockable("a"), dockable("b"));
            Label shared = new Label("Shared header");
            reused.setTabFactory(dockable -> shared);
            DockingPane reusedPane = reused.createPane();
            reused.openDockable(reusedPane, "a", DockingPosition.CENTER);
            reused.openDockable(reusedPane, "b", DockingPosition.CENTER);
            assertThrows(IllegalArgumentException.class, () -> new DockingPaneSkin(reusedPane));
        });
    }

    @Test
    public void atlantaCompanionStylesDockingGroupsWithoutDemoStylesheet() {
        runFx(() -> {
            DockingContext context = context(dockable("a"), dockable("b"), dockable("c"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            context.openDockable(pane, "c", DockingPosition.RIGHT);
            layout(pane);
            Scene scene = pane.getScene();
            scene.getRoot().setStyle("-color-neutral-emphasis-plus: #123456;"
                    + " -color-neutral-emphasis: #654321; -color-bg-default: #eeeeee;"
                    + " -color-bg-subtle: #dddddd; -color-accent-emphasis: #cc1122;"
                    + " -color-border-muted: #abcdef; -color-border-default: #fedcba;"
                    + " -color-fg-default: #111111; -color-fg-emphasis: #ffffff;");
            GemsFXAtlantaFX.applyTo(scene);
            scene.getRoot().applyCss();
            scene.getRoot().layout();

            Region unselected = (Region) title(pane, "a");
            Region inactiveSelected = (Region) title(pane, "b");
            Region activeSelected = (Region) title(pane, "c");
            Region group = (Region) inactiveSelected.getParent().getParent();
            assertNotNull("The AtlantaFX companion must style the tab group border", group.getBorder());
            assertEquals(Color.web("#123456"), group.getBorder().getStrokes().get(0).getTopStroke());
            assertEquals(Color.web("#123456"), unselected.getBorder().getStrokes().get(0).getRightStroke());
            assertEquals(Color.web("#654321"), inactiveSelected.getBackground().getFills().get(0).getFill());
            assertEquals(Color.web("#cc1122"), activeSelected.getBackground().getFills().get(0).getFill());
        });
    }

    @Test
    public void dockingPaneCreatesItsCustomSkinRoleAndStylesheet() {
        invoke(() -> {
            DockingPane pane = layout(context().createPane());

            assertTrue(pane.getSkin() instanceof DockingPaneSkin);
            assertEquals(javafx.scene.AccessibleRole.NODE, pane.getAccessibleRole());
            assertNotNull(pane.getAccessibleRoleDescription());
            assertTrue(pane.getUserAgentStylesheet().endsWith("docking-pane.css"));
            assertTrue(pane.getStyleClass().contains("docking-pane"));
            assertTrue(pane.getLayoutRoot() instanceof DockingLayoutNode.Empty);
            return null;
        });
    }

    @Test
    public void emptyPaneShowsCenteredDockingIllustrationAndRestoresItAfterClosing() {
        invoke(() -> {
            Dockable dockable = dockable("a");
            DockingContext context = context(dockable, dockable("b"));
            context.openDockable(context.createPane(), "b", DockingPosition.CENTER);
            DockingPane pane = layout(context.createPane());
            Node illustration = pane.lookup(".docking-pane-placeholder");
            assertNotNull("An empty pane should show a docking illustration", illustration);
            assertTrue(illustration.getBoundsInParent().getWidth() > 0);
            assertTrue(illustration.getBoundsInParent().getHeight() > 0);
            Region empty = (Region) pane.lookup(".docking-empty");
            assertEquals(empty.getWidth() / 2, illustration.getBoundsInParent().getCenterX(), 0.5);
            assertEquals(empty.getHeight() / 2, illustration.getBoundsInParent().getCenterY(), 0.5);

            context.openDockable(pane, "a", DockingPosition.CENTER);
            assertNull(pane.lookup(".docking-pane-placeholder"));
            assertNull(illustration.getParent());

            assertTrue(context.requestCloseDockable(dockable));
            assertSame(illustration, pane.lookup(".docking-pane-placeholder"));
            return null;
        });
    }

    @Test
    public void placeholderCanBeReplacedClearedAndChangedWhileDockablesAreOpen() {
        invoke(() -> {
            Dockable dockable = dockable("a");
            DockingContext context = context(dockable);
            DockingPane pane = layout(context.createPane());
            Node original = pane.getPlaceholder();
            Label first = new Label("Drop a dockable here");
            pane.setPlaceholder(first);
            assertNull(original.getParent());
            assertNotNull(first.getParent());

            Label replacement = new Label("Empty workspace");
            pane.placeholderProperty().set(replacement);
            assertNull(first.getParent());
            assertNotNull(replacement.getParent());

            pane.setPlaceholder(null);
            assertNull(replacement.getParent());
            assertTrue(((javafx.scene.Parent) pane.lookup(".docking-empty")).getChildrenUnmodifiable().isEmpty());

            context.openDockable(pane, "a", DockingPosition.CENTER);
            pane.setPlaceholder(first);
            assertNull(first.getParent());
            assertNotNull(dockable.getContent().getParent());
            assertTrue(context.requestCloseDockable(dockable));
            assertNotNull(first.getParent());
            return null;
        });
    }

    @Test
    public void disposingSkinReleasesPlaceholderAndItsListener() {
        invoke(() -> {
            DockingPane pane = layout(context().createPane());
            Node original = pane.getPlaceholder();
            pane.setSkin(null);
            assertNull(original.getParent());

            Label replacement = new Label("Empty workspace");
            pane.setPlaceholder(replacement);
            assertNull(replacement.getParent());
            pane.setSkin(new DockingPaneSkin(pane));
            assertNotNull(replacement.getParent());
            return null;
        });
    }

    @Test
    public void placeholderTextAppearsBelowIllustrationAndUpdatesWhenBound() {
        invoke(() -> {
            DockingPanePlaceholder placeholder = layout(new DockingPanePlaceholder("Drop views here"));
            Label label = (Label) placeholder.lookup(".label");
            Node illustration = placeholder.lookup(".illustration");
            assertEquals("Drop views here", label.getText());
            assertTrue(label.isVisible());
            assertTrue(label.isManaged());
            assertTrue(label.getBoundsInParent().getMinY() > illustration.getBoundsInParent().getMaxY());
            assertEquals(illustration.getBoundsInParent().getCenterX(),
                    label.getBoundsInParent().getCenterX(), 0.01);

            javafx.beans.property.StringProperty text = new javafx.beans.property.SimpleStringProperty("An empty workspace. ".repeat(20));
            placeholder.textProperty().bind(text);
            placeholder.getParent().layout();
            assertEquals(text.get(), label.getText());
            assertEquals(text.get(), placeholder.getAccessibleText());
            assertTrue("Long placeholder text should wrap", label.getHeight() > label.getFont().getSize() * 2);

            text.set("");
            placeholder.getParent().layout();
            assertFalse(label.isVisible());
            assertFalse(label.isManaged());
            assertEquals(illustration.getBoundsInParent().getHeight(), placeholder.prefHeight(-1), 0.01);
            text.set(null);
            assertFalse(label.isVisible());
            assertFalse(label.isManaged());
            return null;
        });
    }

    @Test
    public void defaultPlaceholderDisplaysLocalizedTextIncludingRootBundle() {
        invoke(() -> {
            Locale originalLocale = ResourceBundleManager.getLocale();
            try {
                Map<Locale, String> translations = Map.of(
                        Locale.ENGLISH, "Drag views here to dock them.",
                        Locale.GERMAN, "Ziehen Sie Ansichten hierher, um sie anzudocken.",
                        Locale.CHINESE, "将视图拖到此处以停靠。",
                        Locale.ROOT, "Drag views here to dock them.");
                translations.forEach((locale, expected) -> {
                    ResourceBundleManager.setLocale(locale);
                    DockingPanePlaceholder placeholder = layout(new DockingPanePlaceholder());
                    Label label = (Label) placeholder.lookup(".label");
                    assertEquals("Placeholder text for " + locale, expected, label.getText());
                    assertTrue(label.isVisible());
                    assertTrue(label.isManaged());
                    assertEquals(expected, placeholder.getAccessibleText());
                });
            } finally {
                ResourceBundleManager.setLocale(originalLocale);
            }
            return null;
        });
    }

    @Test
    public void openedDockablesAreInsertedAtTheRequestedPosition() {
        invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"), dockable("c"));
            DockingPane pane = context.createPane();

            context.openDockable(pane, "a", DockingPosition.RIGHT);
            DockingLayoutNode.Tabs root = (DockingLayoutNode.Tabs) pane.getLayoutRoot();
            assertEquals(List.of("a"), root.getDockableIds());

            context.openDockable(pane, "b", DockingPosition.CENTER);
            root = (DockingLayoutNode.Tabs) pane.getLayoutRoot();
            assertEquals(List.of("a", "b"), root.getDockableIds());
            assertEquals("b", pane.getActiveDockable().getId());

            context.openDockable(pane, "c", DockingPosition.BOTTOM);
            DockingLayoutNode.Split split = (DockingLayoutNode.Split) pane.getLayoutRoot();
            assertEquals(Orientation.VERTICAL, split.getOrientation());
            assertEquals(List.of("a", "b"), ((DockingLayoutNode.Tabs) split.getChildren().get(0)).getDockableIds());
            assertEquals(List.of("c"), ((DockingLayoutNode.Tabs) split.getChildren().get(1)).getDockableIds());
            return null;
        });
    }

    @Test
    public void everyDockableGetsItsOwnTitleAndOnlySelectedContentIsAttached() {
        invoke(() -> {
            Dockable a = dockable("a");
            Dockable b = dockable("b");
            DockingContext context = context(a, b);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            layout(pane);

            assertEquals(2, titles(pane).size());
            assertEquals(2, pane.lookupAll(".docking-tab-close-button").size());
            assertTrue(pane.lookupAll(".tab-pane").isEmpty());
            assertNull(a.getContent().getParent());
            assertNotNull(b.getContent().getParent());

            press(title(pane, "a"), KeyCode.ENTER);
            pane.applyCss();
            pane.layout();

            assertSame(a, pane.getActiveDockable());
            assertNotNull(a.getContent().getParent());
            assertNull(b.getContent().getParent());
            return null;
        });
    }

    @Test
    public void singleDockableTitleFillsAvailableHeaderAndKeepsItsCloseButtonAtTheRight() {
        invoke(() -> {
            DockingContext context = context(dockable("a"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            layout(pane);
            Region strip = (Region) pane.lookup(".docking-tab-strip");
            Region header = (Region) title(pane, "a");
            Node close = header.lookup(".docking-tab-close-button");
            close.getParent().setOpacity(1);
            pane.layout();

            assertEquals(0, header.getLayoutX(), 0.01);
            assertEquals(0, header.getLayoutY(), 0.01);
            Region actions = (Region) pane.lookup(".docking-tab-pane-actions");
            assertEquals(strip.getWidth() - actions.getWidth(), header.getWidth(), 0.01);
            assertEquals(strip.getHeight(), header.getHeight(), 0.01);
            assertEquals(header.getWidth() - header.getInsets().getRight(),
                    header.sceneToLocal(close.localToScene(close.getBoundsInLocal())).getMaxX(), 1);
            return null;
        });
    }

    @Test
    public void dockableHeadersShareTheStripEquallyAndTruncateLongTitlesWhenResized() {
        invoke(() -> {
            Region graphic = new Region();
            graphic.setPrefSize(16, 40);
            DockingContext context = context(
                    new Dockable("a", "Long editor title ".repeat(20), new Label("Editor")),
                    dockable("b"),
                    new Dockable("c", "Inspector", graphic, new Label("Inspector")));
            DockingPane pane = context.createPane();
            for (String id : List.of("a", "b", "c")) {
                context.openDockable(pane, id, DockingPosition.CENTER);
            }
            layout(pane);
            for (Node header : titles(pane)) {
                header.lookup(".docking-tab-close-button").getParent().setOpacity(1);
            }

            for (double width : new double[]{800, 360}) {
                pane.resize(width, 400);
                pane.layout();
                Region strip = (Region) pane.lookup(".docking-tab-strip");
                Region actions = (Region) pane.lookup(".docking-tab-pane-actions");
                double tabsWidth = strip.getWidth() - actions.getWidth();
                int index = 0;
                for (String id : List.of("a", "b", "c")) {
                    Region header = (Region) title(pane, id);
                    Node close = header.lookup(".docking-tab-close-button");
                    assertEquals(tabsWidth / 3, header.getWidth(), 1);
                    assertEquals(index++ * tabsWidth / 3, header.getLayoutX(), 1);
                    assertEquals(0, header.getLayoutY(), 0.01);
                    assertEquals(strip.getHeight(), header.getHeight(), 0.01);
                    assertEquals(header.getWidth() - header.getInsets().getRight(),
                            header.sceneToLocal(close.localToScene(close.getBoundsInLocal())).getMaxX(), 1);
                }
                Label label = (Label) title(pane, "a").lookup(".docking-tab-title");
                Text renderedTitle = (Text) label.lookup(".text");
                assertTrue("Long titles must ellipsize instead of pushing other headers aside",
                        renderedTitle.getText().endsWith("..."));
                Node close = title(pane, "a").lookup(".docking-tab-close-button");
                assertTrue(label.getBoundsInParent().getMaxX()
                        <= close.getParent().getBoundsInParent().getMinX());
            }
            return null;
        });
    }

    @Test
    public void openingDockableAfterPaneIsMountedRendersItsTitleAndContent() {
        invoke(() -> {
            Dockable a = dockable("a");
            Dockable b = dockable("b");
            DockingContext context = context(a, b);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            layout(pane);

            context.openDockable(pane, "b", DockingPosition.CENTER);
            pane.applyCss();
            pane.layout();

            assertEquals(2, titles(pane).size());
            assertNotNull(title(pane, "b"));
            assertNull(a.getContent().getParent());
            assertNotNull(b.getContent().getParent());
            return null;
        });
    }

    @Test
    public void openingDockableAfterDividerChangeImmediatelyUpdatesSplitLayout() {
        invoke(() -> {
            Dockable search = dockable("search");
            DockingContext context = context(dockable("a"), dockable("b"), dockable("c"), search);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.RIGHT);
            context.openDockable(pane, "c", DockingPosition.BOTTOM);
            layout(pane);

            javafx.scene.control.SplitPane split =
                    (javafx.scene.control.SplitPane) pane.lookup(".docking-split");
            split.setDividerPositions(0.3);
            context.openDockable(pane, "search", DockingPosition.CENTER);
            pane.applyCss();
            pane.layout();

            assertEquals(4, titles(pane).size());
            assertSame(pane.getScene(), title(pane, "search").getScene());
            assertSame(pane.getScene(), search.getContent().getScene());
            assertSame(search, pane.getActiveDockable());
            return null;
        });
    }

    @Test
    public void pressingSelectedOrUnselectedTitleKeepsDragSourceInScene() {
        invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            layout(pane);

            for (String id : List.of("b", "a")) {
                Node source = title(pane, id);
                Scene scene = source.getScene();

                mouse(source.lookup(".docking-tab-title"), MouseEvent.MOUSE_PRESSED, true);

                assertSame("The pressed title must stay attached until drag detection", scene, source.getScene());
                assertSame(source, title(pane, id));
            }
            return null;
        });
    }

    @Test
    public void dragImageSnapshotsMountedContentWithoutReparentingOrResizingIt() {
        invoke(() -> {
            Region content = new Region();
            content.setStyle("-fx-background-color: red;");
            Dockable dockable = new Dockable("a", "Editor", content);
            DockingContext context = context(dockable);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            layout(pane);
            Node parent = content.getParent();
            Scene scene = content.getScene();
            double width = content.getWidth();
            double height = content.getHeight();

            Image image = (Image) invokeSkinPrivate((DockingPaneSkin) pane.getSkin(),
                    "createDockableDragView", new Class<?>[]{String.class}, "a");

            assertTrue("Drag image width: " + image.getWidth(), image.getWidth() <= 320);
            assertTrue("Drag image height: " + image.getHeight(), image.getHeight() <= 240);
            Rectangle2D renderedContent = coloredBounds(image, Color.RED);
            assertEquals(width / height, renderedContent.getWidth() / renderedContent.getHeight(), 0.03);
            assertSame(parent, content.getParent());
            assertSame(scene, content.getScene());
            assertEquals(width, content.getWidth(), 0);
            assertEquals(height, content.getHeight(), 0);
            assertSame(dockable, pane.getActiveDockable());
            return null;
        });
    }

    @Test
    public void dragImageUsesAtlantaFxPreviewColors() {
        invoke(() -> {
            DockingContext context = context(dockable("a"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            layout(pane);
            Scene scene = pane.getScene();
            scene.getStylesheets().add(getClass().getResource("docking-drag-theme.css").toExternalForm());
            GemsFXAtlantaFX.applyTo(scene);
            scene.getRoot().applyCss();
            scene.getRoot().layout();

            Image image = (Image) invokeSkinPrivate((DockingPaneSkin) pane.getSkin(),
                    "createDockableDragView", new Class<?>[]{String.class}, "a");

            assertEquals(Color.web("#123456"), image.getPixelReader().getColor(5, 5));
            assertEquals(Color.web("#654321"), image.getPixelReader().getColor(0, 0));
            coloredBounds(image, Color.LIME);
            return null;
        });
    }

    @Test
    public void dragImageRendersUnselectedContentWithoutChangingSelectionOrLeavingItAttached() {
        invoke(() -> {
            Region content = new Region();
            content.setPrefSize(800, 400);
            content.setStyle("-fx-background-color: blue;");
            Dockable hidden = new Dockable("a", "Background editor", content);
            Dockable selected = dockable("b");
            DockingContext context = context(hidden, selected);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            layout(pane);
            double width = content.getWidth();
            double height = content.getHeight();
            Node selectedParent = selected.getContent().getParent();

            Image image = (Image) invokeSkinPrivate((DockingPaneSkin) pane.getSkin(),
                    "createDockableDragView", new Class<?>[]{String.class}, "a");

            Rectangle2D renderedContent = coloredBounds(image, Color.BLUE);
            assertEquals(2, renderedContent.getWidth() / renderedContent.getHeight(), 0.03);
            assertNull(content.getParent());
            assertNull(content.getScene());
            assertEquals(width, content.getWidth(), 0);
            assertEquals(height, content.getHeight(), 0);
            assertSame(selected, pane.getActiveDockable());
            assertSame(selectedParent, selected.getContent().getParent());
            return null;
        });
    }

    @Test
    public void clickingTitleSelectsItsContent() {
        invoke(() -> {
            Dockable a = dockable("a");
            Dockable b = dockable("b");
            DockingContext context = context(a, b);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            layout(pane);
            Node label = title(pane, "a").lookup(".docking-tab-title");

            mouse(label, MouseEvent.MOUSE_PRESSED, true);
            mouse(label, MouseEvent.MOUSE_RELEASED, true);
            mouse(label, MouseEvent.MOUSE_CLICKED, true);

            assertSame(a, pane.getActiveDockable());
            assertNotNull(a.getContent().getParent());
            assertNull(b.getContent().getParent());
            return null;
        });
    }

    @Test
    public void clickAfterDraggingDoesNotSelectOrRebuildTheSource() {
        invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            layout(pane);
            Node source = title(pane, "a");
            DockingLayoutNode before = pane.getLayoutRoot();

            mouse(source, MouseEvent.MOUSE_PRESSED, true);
            mouse(source, MouseEvent.MOUSE_RELEASED, false);
            mouse(source, MouseEvent.MOUSE_CLICKED, false);

            assertSame(before, pane.getLayoutRoot());
            assertEquals("b", pane.getActiveDockable().getId());
            assertSame(source, title(pane, "a"));
            return null;
        });
    }

    @Test
    public void closeButtonClickDoesNotSelectItsTabWhenCloseIsVetoed() {
        invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            context.setCanCloseDockable(d -> false);
            layout(pane);
            Button close = (Button) title(pane, "a").lookup(".docking-tab-close-button");
            DockingLayoutNode before = pane.getLayoutRoot();

            close.fire();
            mouse(close, MouseEvent.MOUSE_CLICKED, true);

            assertSame(before, pane.getLayoutRoot());
            assertEquals("b", pane.getActiveDockable().getId());
            assertEquals(2, context.getDockables().size());
            return null;
        });
    }

    @Test
    public void closeablePropertyControlsCloseButtonAndCloseRequests() {
        runFx(() -> {
            Dockable dockable = dockable("a");
            DockingContext context = context(dockable);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            layout(pane);
            Button close = (Button) title(pane, "a").lookup(".docking-tab-close-button");
            assertTrue(dockable.isCloseable());
            assertTrue(close.isVisible());
            SimpleBooleanProperty closeable = new SimpleBooleanProperty(true);
            dockable.closeableProperty().bind(closeable);
            closeable.set(false);
            assertFalse(close.isVisible());
            assertFalse(close.isManaged());
            assertFalse(context.canCloseDockable(dockable));
            assertFalse(context.requestCloseDockable(dockable));
            press(title(pane, "a"), KeyCode.DELETE);
            assertSame(dockable, pane.getActiveDockable());
            closeable.set(true);
            assertTrue(close.isVisible());
            assertTrue(close.isManaged());
            close.fire();
            assertTrue(context.getDockables().isEmpty());
        });
    }

    @Test
    public void clickingCloseDisposesDockable() {
        runFx(() -> {
            AtomicInteger disposals = new AtomicInteger();
            Dockable dockable = new Dockable("a", "A", new Label()) {
                @Override
                protected void dispose() {
                    disposals.incrementAndGet();
                }
            };
            DockingContext context = context(dockable);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            layout(pane);
            ((Button) title(pane, "a").lookup(".docking-tab-close-button")).fire();
            assertTrue(context.getDockables().isEmpty());
            assertEquals(1, disposals.get());
        });
    }

    @Test
    public void closeButtonAndKeyboardRespectCloseRequestCallback() {
        runFx(() -> {
            AtomicInteger requests = new AtomicInteger();
            Dockable dockable = dockable("a");
            dockable.setOnCloseRequest(() -> {
                requests.incrementAndGet();
                return false;
            });
            DockingContext context = context(dockable);
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            layout(pane);

            ((Button) title(pane, "a").lookup(".docking-tab-close-button")).fire();
            press(title(pane, "a"), KeyCode.DELETE);
            assertSame(dockable, pane.getActiveDockable());
            assertEquals(2, requests.get());
        });
    }

    @Test
    public void skinDoesNotUseJavaFxTabPane() {
        invoke(() -> {
            DockingContext context = context(dockable("a"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            layout(pane);

            assertFalse(containsTabPane(pane));
            return null;
        });
    }

    private static boolean containsTabPane(Node node) {
        if (node instanceof TabPane) {
            return true;
        }
        if (node instanceof javafx.scene.Parent) {
            for (Node child : ((javafx.scene.Parent) node).getChildrenUnmodifiable()) {
                if (containsTabPane(child)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    public void arrowKeysMoveSelectionBetweenTitles() {
        invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            layout(pane);

            press(title(pane, "b"), KeyCode.LEFT);
            assertEquals("a", pane.getActiveDockable().getId());
            press(title(pane, "a"), KeyCode.RIGHT);
            assertEquals("b", pane.getActiveDockable().getId());
            return null;
        });
    }

    @Test
    public void keyboardCloseRemovesDockableWhenPolicyAllows() {
        invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            layout(pane);

            press(title(pane, "b"), KeyCode.DELETE);
            pane.applyCss();
            pane.layout();

            assertEquals(1, context.getDockables().size());
            assertEquals(List.of("a"), ((DockingLayoutNode.Tabs) pane.getLayoutRoot()).getDockableIds());
            assertEquals("a", pane.getActiveDockable().getId());
            assertEquals(1, titles(pane).size());
            return null;
        });
    }

    @Test
    public void closeButtonHonoursVeto() {
        invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            layout(pane);
            context.setCanCloseDockable(d -> false);
            DockingLayoutNode before = pane.getLayoutRoot();

            ((Button) title(pane, "b").lookup(".docking-tab-close-button")).fire();
            press(title(pane, "b"), KeyCode.DELETE);

            assertEquals(2, context.getDockables().size());
            assertSame(before, pane.getLayoutRoot());
            assertEquals("b", pane.getActiveDockable().getId());
            assertEquals(2, titles(pane).size());

            context.setCanCloseDockable(d -> true);
            ((Button) title(pane, "b").lookup(".docking-tab-close-button")).fire();
            assertEquals(1, context.getDockables().size());
            return null;
        });
    }

    @Test
    public void selectDockableUpdatesSnapshotAndActiveDockable() {
        invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);

            pane.selectDockable("a");

            assertEquals("a", ((DockingLayoutNode.Tabs) pane.getLayoutRoot()).getSelectedId());
            assertEquals("a", pane.getActiveDockable().getId());
            assertThrows(IllegalArgumentException.class, () -> pane.selectDockable("missing"));
            return null;
        });
    }

    @Test
    public void publicPaneMutationsRejectCallsOffTheFxThread() {
        DockingPane pane = invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"));
            DockingPane created = context.createPane();
            context.openDockable(created, "a", DockingPosition.CENTER);
            context.openDockable(created, "b", DockingPosition.RIGHT);
            return created;
        });

        assertThrows(IllegalStateException.class, () -> pane.selectDockable("a"));
        assertThrows(IllegalStateException.class, () -> pane.updateDividerPositions(List.of(), List.of(0.7)));
        assertThrows(IllegalStateException.class, () -> pane.canMoveDockableToPaneEdge("a", DockingPosition.BOTTOM));
        assertThrows(IllegalStateException.class, () -> pane.moveDockableToPaneEdge("a", DockingPosition.BOTTOM));
    }

    @Test
    public void dividerVectorChangesPublishOneSnapshotAndRejectInvalidUpdatesAtomically() {
        runFx(() -> {
            DockingContext context = context(dockable("a"), dockable("b"), dockable("c"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.RIGHT);
            context.openDockable(pane, "c", DockingPosition.RIGHT);
            AtomicInteger snapshots = new AtomicInteger();
            pane.layoutRootProperty().addListener(obs -> snapshots.incrementAndGet());
            DockingLayoutNode before = pane.getLayoutRoot();
            assertThrows(IllegalArgumentException.class,
                    () -> pane.updateDividerPositions(List.of(), List.of(0.8, 0.2)));
            assertSame(before, pane.getLayoutRoot());
            assertEquals(0, snapshots.get());
            pane.updateDividerPositions(List.of(), List.of(0.3, 0.7));
            assertEquals(1, snapshots.get());
            assertEquals(List.of(0.3, 0.7), ((DockingLayoutNode.Split) pane.getLayoutRoot()).getDividerPositions());
        });
    }

    @Test
    public void flattenedDividersResizeOnlyAdjacentItemsAndPreserveSavedProportions() {
        runFx(() -> {
            for (Orientation orientation : Orientation.values()) {
                DockingPosition direction = orientation == Orientation.HORIZONTAL
                        ? DockingPosition.RIGHT : DockingPosition.BOTTOM;
                DockingContext context = context(dockable("a"), dockable("b"), dockable("c"), dockable("d"));
                DockingPane pane = context.createPane();
                context.openDockable(pane, "a", DockingPosition.CENTER);
                context.openDockable(pane, "b", direction);
                context.openDockable(pane, "c", direction);
                pane.selectDockable("a");
                context.openDockable(pane, "d", direction);
                layout(pane);
                SplitPane split = (SplitPane) pane.lookup(".docking-split");
                assertEquals(4, split.getItems().size());
                assertEquals(1, pane.lookupAll(".docking-split").size());
                assertArrayEquals(new double[]{0.25, 0.5, 0.75}, split.getDividerPositions(), 0.002);

                for (int divider = 0; divider < 3; divider++) {
                    double[] sizes = split.getItems().stream().mapToDouble(item ->
                            orientation == Orientation.HORIZONTAL
                                    ? item.getLayoutBounds().getWidth() : item.getLayoutBounds().getHeight()).toArray();
                    double[] positions = split.getDividerPositions();
                    split.setDividerPosition(divider, positions[divider] + 0.04);
                    pane.layout();
                    assertSame(split, pane.lookup(".docking-split"));
                    for (int item = 0; item < 4; item++) {
                        double size = orientation == Orientation.HORIZONTAL
                                ? split.getItems().get(item).getLayoutBounds().getWidth()
                                : split.getItems().get(item).getLayoutBounds().getHeight();
                        if (item == divider) {
                            assertTrue("The preceding dockable must grow", size > sizes[item]);
                        } else if (item == divider + 1) {
                            assertTrue("The following dockable must shrink", size < sizes[item]);
                        } else {
                            assertEquals("Other dockables must retain their size", sizes[item], size, 1);
                        }
                    }
                    positions = split.getDividerPositions();
                    DockingLayoutNode.Split root = (DockingLayoutNode.Split) pane.getLayoutRoot();
                    assertEquals(4, root.getChildren().size());
                    assertArrayEquals(positions, root.getDividerPositions().stream()
                            .mapToDouble(Double::doubleValue).toArray(), 0);
                }
                pane.selectDockable("a");
                assertSame(split, pane.lookup(".docking-split"));
                double[] positions = split.getDividerPositions();
                DockingContext restoredContext = context(dockable("a"), dockable("b"), dockable("c"), dockable("d"));
                DockingPane restored = restoredContext.createPane();
                restoredContext.restoreLayout(context.getLayout());
                layout(restored);
                SplitPane restoredSplit = (SplitPane) restored.lookup(".docking-split");
                assertEquals(4, restoredSplit.getItems().size());
                assertArrayEquals(positions, restoredSplit.getDividerPositions(), 0.002);
            }
        });
    }

    @Test
    public void flatteningStopsAtOppositeOrientationSplits() {
        runFx(() -> {
            DockingContext context = context(dockable("a"), dockable("b"), dockable("c"), dockable("d"), dockable("e"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.RIGHT);
            context.openDockable(pane, "c", DockingPosition.RIGHT);
            context.openDockable(pane, "d", DockingPosition.BOTTOM);
            context.openDockable(pane, "e", DockingPosition.BOTTOM);
            layout(pane);
            SplitPane outer = (SplitPane) pane.lookup(".docking-split");
            assertEquals(3, outer.getItems().size());
            assertEquals(2, pane.lookupAll(".docking-split").size());
            SplitPane inner = (SplitPane) outer.getItems().get(2);
            assertEquals(Orientation.VERTICAL, inner.getOrientation());
            assertEquals(3, inner.getItems().size());
            double[] positions = outer.getDividerPositions();
            inner.setDividerPosition(0, 0.7);
            pane.layout();
            assertArrayEquals(positions, outer.getDividerPositions(), 0);
            DockingLayoutNode.Split root = (DockingLayoutNode.Split) pane.getLayoutRoot();
            DockingLayoutNode.Split vertical = (DockingLayoutNode.Split) root.getChildren().get(2);
            assertArrayEquals(inner.getDividerPositions(), vertical.getDividerPositions().stream()
                    .mapToDouble(Double::doubleValue).toArray(), 0);
        });
    }

    @Test
    public void flattenedCollapsedRangesRetainFiniteModelRatios() {
        runFx(() -> {
            DockingContext context = context(dockable("a"), dockable("b"), dockable("c"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.RIGHT);
            context.openDockable(pane, "c", DockingPosition.RIGHT);
            layout(pane);
            SplitPane split = (SplitPane) pane.lookup(".docking-split");
            assertEquals(2, split.getDividers().size());
            for (double endpoint : new double[]{0, 1}) {
                split.setDividerPositions(endpoint, endpoint);
                DockingLayoutNode.Split root = (DockingLayoutNode.Split) pane.getLayoutRoot();
                assertEquals(3, root.getChildren().size());
                assertTrue(root.getDividerPositions().stream().allMatch(Double::isFinite));
                assertNotNull(context.getLayout());
            }
        });
    }

    @Test
    public void draggingDividersUpdatesSnapshotWithoutRebuildingTheDraggedSplit() {
        invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"), dockable("c"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.RIGHT);
            context.openDockable(pane, "c", DockingPosition.BOTTOM);
            layout(pane);

            List<Node> splits = new ArrayList<>(pane.lookupAll(".docking-split"));
            javafx.scene.control.SplitPane outer = (javafx.scene.control.SplitPane) splits.get(0);
            javafx.scene.control.SplitPane inner = (javafx.scene.control.SplitPane) splits.get(1);

            outer.setDividerPositions(0.3);
            inner.setDividerPositions(0.8);

            DockingLayoutNode.Split root = (DockingLayoutNode.Split) pane.getLayoutRoot();
            assertEquals(0.3, root.getDividerPositions().get(0), 1e-9);
            assertEquals(0.8, ((DockingLayoutNode.Split) root.getChildren().get(1)).getDividerPositions().get(0), 1e-9);
            assertSame(outer, pane.lookup(".docking-split"));
            assertEquals(0.3, outer.getDividerPositions()[0], 1e-9);

            pane.selectDockable("a");
            root = (DockingLayoutNode.Split) pane.getLayoutRoot();
            assertEquals(0.3, root.getDividerPositions().get(0), 1e-9);
            assertEquals(0.3, ((javafx.scene.control.SplitPane) pane.lookup(".docking-split"))
                    .getDividerPositions()[0], 1e-9);
            return null;
        });
    }

    @Test
    public void draggingDividersToEndpointsPreservesVisibleProportion() {
        invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.RIGHT);
            layout(pane);

            javafx.scene.control.SplitPane split = (javafx.scene.control.SplitPane) pane.lookup(".docking-split");
            for (double endpoint : new double[]{0.0, 1.0}) {
                split.setDividerPositions(endpoint);
                assertEquals(endpoint, ((DockingLayoutNode.Split) pane.getLayoutRoot()).getDividerPositions().get(0), 0);
                assertSame(split, pane.lookup(".docking-split"));
                assertEquals(endpoint, split.getDividerPositions()[0], 0);
            }

            pane.selectDockable("a");
            assertEquals(1.0, ((DockingLayoutNode.Split) pane.getLayoutRoot()).getDividerPositions().get(0), 0);
            assertEquals(1.0, ((javafx.scene.control.SplitPane) pane.lookup(".docking-split"))
                    .getDividerPositions()[0], 0);
            return null;
        });
    }

    @Test
    public void resolverPathReordersWithinSameGroupUsingHoveredTitle() {
        invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"), dockable("c"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            context.openDockable(pane, "c", DockingPosition.CENTER);

            assertTrue(pane.moveDockable("c", 50, 50, 100, 100, "a"));
            DockingLayoutNode.Tabs tabs = (DockingLayoutNode.Tabs) pane.getLayoutRoot();
            assertEquals(List.of("a", "c", "b"), tabs.getDockableIds());
            assertEquals("c", tabs.getSelectedId());
            return null;
        });
    }

    @Test
    public void resolverPathMovesToEdgeWithExpectedSplitOrientationAndOrder() {
        invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"), dockable("c"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            context.openDockable(pane, "c", DockingPosition.RIGHT);

            assertTrue(pane.moveDockable("a", 98, 50, 100, 100, "c"));
            DockingLayoutNode.Split root = (DockingLayoutNode.Split) pane.getLayoutRoot();
            assertEquals(Orientation.HORIZONTAL, root.getOrientation());
            assertEquals(List.of("b"), ((DockingLayoutNode.Tabs) root.getChildren().get(0)).getDockableIds());
            assertEquals(3, root.getChildren().size());
            assertEquals(List.of("c"), ((DockingLayoutNode.Tabs) root.getChildren().get(1)).getDockableIds());
            assertEquals(List.of("a"), ((DockingLayoutNode.Tabs) root.getChildren().get(2)).getDockableIds());
            return null;
        });
    }

    @Test
    public void resolverPathSplitsSelectedTabFromItsOwnGroupAtAnEdge() {
        invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);

            assertTrue(pane.moveDockable("b", 2, 50, 100, 100, "b"));

            DockingLayoutNode.Split split = (DockingLayoutNode.Split) pane.getLayoutRoot();
            assertEquals(Orientation.HORIZONTAL, split.getOrientation());
            assertEquals(List.of("b"), ((DockingLayoutNode.Tabs) split.getChildren().get(0)).getDockableIds());
            assertEquals(List.of("a"), ((DockingLayoutNode.Tabs) split.getChildren().get(1)).getDockableIds());
            return null;
        });
    }

    @Test
    public void paneEdgeApiPlacesDockableBelowAllExistingGroups() {
        invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"), dockable("c"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.RIGHT);
            context.openDockable(pane, "c", DockingPosition.CENTER);
            layout(pane);

            assertTrue(pane.canMoveDockableToPaneEdge("c", DockingPosition.BOTTOM));
            assertTrue(pane.moveDockableToPaneEdge("c", DockingPosition.BOTTOM));
            pane.applyCss();
            pane.layout();

            DockingLayoutNode.Split root = (DockingLayoutNode.Split) pane.getLayoutRoot();
            assertEquals(Orientation.VERTICAL, root.getOrientation());
            DockingLayoutNode.Split top = (DockingLayoutNode.Split) root.getChildren().get(0);
            assertEquals(Orientation.HORIZONTAL, top.getOrientation());
            assertEquals(List.of("a"), ((DockingLayoutNode.Tabs) top.getChildren().get(0)).getDockableIds());
            assertEquals(List.of("b"), ((DockingLayoutNode.Tabs) top.getChildren().get(1)).getDockableIds());
            assertEquals(List.of("c"), ((DockingLayoutNode.Tabs) root.getChildren().get(1)).getDockableIds());
            assertEquals("c", pane.getActiveDockable().getId());
            assertEquals(3, titles(pane).size());
            return null;
        });
    }

    @Test
    public void resolverPathMovesToTopAndBottomWithExpectedOrder() {
        invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"), dockable("c"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            context.openDockable(pane, "c", DockingPosition.RIGHT);

            assertTrue(pane.moveDockable("a", 70, 2, 100, 100, "c"));
            DockingLayoutNode.Split root = (DockingLayoutNode.Split) pane.getLayoutRoot();
            DockingLayoutNode.Split topSplit = (DockingLayoutNode.Split) root.getChildren().get(1);
            assertEquals(Orientation.VERTICAL, topSplit.getOrientation());
            assertEquals(List.of("a"), ((DockingLayoutNode.Tabs) topSplit.getChildren().get(0)).getDockableIds());
            assertEquals(List.of("c"), ((DockingLayoutNode.Tabs) topSplit.getChildren().get(1)).getDockableIds());

            assertTrue(pane.moveDockable("a", 70, 98, 100, 100, "c"));
            root = (DockingLayoutNode.Split) pane.getLayoutRoot();
            DockingLayoutNode.Split bottomSplit = (DockingLayoutNode.Split) root.getChildren().get(1);
            assertEquals(Orientation.VERTICAL, bottomSplit.getOrientation());
            assertEquals(List.of("c"), ((DockingLayoutNode.Tabs) bottomSplit.getChildren().get(0)).getDockableIds());
            assertEquals(List.of("a"), ((DockingLayoutNode.Tabs) bottomSplit.getChildren().get(1)).getDockableIds());
            return null;
        });
    }

    @Test
    public void movingToCenterCollapsesEmptyGroupsAndRedundantSplits() {
        invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.RIGHT);

            assertTrue(pane.moveDockable("b", 20, 50, 100, 100, "a"));
            assertTrue(pane.getLayoutRoot() instanceof DockingLayoutNode.Tabs);
            assertEquals(List.of("a", "b"), ((DockingLayoutNode.Tabs) pane.getLayoutRoot()).getDockableIds());
            return null;
        });
    }

    @Test
    public void edgeMoveAlsoCollapsesSourceGroupAndRedundantSplit() {
        invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.RIGHT);

            assertTrue(pane.moveDockable("a", 70, 2, 100, 100, "b"));
            DockingLayoutNode.Split root = (DockingLayoutNode.Split) pane.getLayoutRoot();
            assertEquals(Orientation.VERTICAL, root.getOrientation());
            assertEquals(List.of("a"), ((DockingLayoutNode.Tabs) root.getChildren().get(0)).getDockableIds());
            assertEquals(List.of("b"), ((DockingLayoutNode.Tabs) root.getChildren().get(1)).getDockableIds());
            return null;
        });
    }

    @Test
    public void resolverPathKeepsSourceWhenDropIsRejectedOrCancelled() {
        invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"), dockable("c"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            context.openDockable(pane, "c", DockingPosition.RIGHT);

            DockingLayoutNode beforeRejectedMove = pane.getLayoutRoot();
            assertFalse(pane.moveDockable("c", 75, 50, 100, 100, null));
            assertFalse(pane.moveDockable("a", 50, 50, 0, 100, "b"));
            assertSame(beforeRejectedMove, pane.getLayoutRoot());
            assertEquals(List.of("a", "b"), ((DockingLayoutNode.Tabs) ((DockingLayoutNode.Split) pane.getLayoutRoot())
                    .getChildren().get(0)).getDockableIds());
            return null;
        });
    }

    @Test
    public void skinResolverUsesHoveredPickPathAndDragDoneClearsPreview() {
        invoke(() -> {
            DockingContext context = context(dockable("a"), dockable("b"), dockable("c"));
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.CENTER);
            context.openDockable(pane, "c", DockingPosition.CENTER);
            layout(pane);

            DockingPaneSkin skin = (DockingPaneSkin) pane.getSkin();
            Node picked = title(pane, "a").lookup(".docking-tab-title");
            Object resolved = invokeSkinPrivate(skin, "resolveDropTarget",
                    new Class<?>[]{double.class, double.class, Node.class, String.class}, 50d, 50d, picked, "c");
            assertNotNull(resolved);
            try {
                String targetId = (String) resolved.getClass().getMethod("getTargetId").invoke(resolved);
                assertEquals("a", targetId);
            } catch (ReflectiveOperationException ex) {
                throw new AssertionError(ex);
            }

            invokeSkinPrivate(skin, "showDropPreview",
                    new Class<?>[]{resolved.getClass(), String.class, boolean.class}, resolved, "c", false);
            Node zonePreview = pane.lookup(".docking-drop-zone-preview");
            assertNotNull(zonePreview);
            assertTrue(zonePreview.isVisible());

            DockingLayoutNode before = pane.getLayoutRoot();
            assertFalse(pane.moveDockable("c", 50, 50, 100, 100, null));
            invokeSkinPrivate(skin, "finishDrag", new Class<?>[]{});
            assertFalse(zonePreview.isVisible());
            assertSame(before, pane.getLayoutRoot());
            return null;
        });
    }
}
