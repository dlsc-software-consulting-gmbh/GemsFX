package com.dlsc.gemsfx.docking;

import com.dlsc.gemsfx.FxTestBase;

import javafx.event.Event;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.input.DragEvent;
import javafx.scene.input.PickResult;
import javafx.scene.input.TransferMode;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public class DockingContextDropTest extends FxTestBase {

    private static DockingContext context() {
        return new DockingContext((creationPane, id) -> Optional.of(dockable(id)), pane -> {
            throw new AssertionError("A drop must not create a floating window");
        });
    }

    private static Dockable dockable(String id) {
        return new Dockable(id, id, new Group());
    }

    private static DragEvent dropEvent() {
        return new DragEvent(DragEvent.DRAG_DROPPED, null, 100, 100, 100, 100,
                TransferMode.COPY, new Group(), null, new PickResult(null, 100, 100));
    }

    @Test
    public void acceptedDropCreatesAndRegistersOneSelectedDockableInAnEmptyPane() {
        runFx(() -> {
            DockingContext context = context();
            DockingPane pane = context.createPane();
            DragEvent event = dropEvent();
            Dockable created = dockable("new");
            AtomicInteger calls = new AtomicInteger();
            context.setDockableDropPredicate(candidate -> candidate == event);
            context.setDockableDropFactory(candidate -> {
                assertSame(event, candidate);
                calls.incrementAndGet();
                return created;
            });

            assertTrue(context.canAcceptDockableDrop(event));
            assertTrue(context.canAcceptDockableDrop(event));
            assertEquals(0, calls.get());
            assertEquals(Optional.of(created), context.dropDockable(pane, event, null, DockingPosition.CENTER));
            assertEquals(1, calls.get());
            assertEquals(List.of(created), context.getDockables());
            assertEquals(List.of(created), pane.getDockables());
            assertSame(created, pane.getActiveDockable());
            assertSame(pane, created.getDockingPane());
        });
    }

    @Test
    public void externalContentDropIsUnaffectedByDockingToggle() {
        runFx(() -> {
            DockingContext context = context();
            DockingPane pane = context.createPane();
            context.setDockingEnabled(false);
            DragEvent event = dropEvent();
            Dockable created = dockable("new");
            context.setDockableDropPredicate(candidate -> candidate == event);
            context.setDockableDropFactory(candidate -> created);

            assertTrue(context.canAcceptDockableDrop(event));
            assertEquals(Optional.of(created),
                    context.dropDockable(pane, event, null, DockingPosition.CENTER));
            assertSame(pane, created.getDockingPane());
        });
    }

    @Test
    public void droppingIntoEmptyRegularLayoutDoesNotJoinActiveInternalFloatingGroup() {
        runFx(() -> {
            DockingContext context = context();
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.floatDockableInternally("a", new javafx.geometry.Rectangle2D(25, 30, 300, 180));
            context.setDockableDropPredicate(event -> true);
            context.setDockableDropFactory(event -> dockable("new"));
            assertTrue(context.dropDockable(pane, dropEvent(), null, DockingPosition.CENTER).isPresent());
            assertTrue(pane.getLayoutRoot() instanceof DockingLayoutNode.Tabs);
            assertEquals(List.of("new"), ((DockingLayoutNode.Tabs) pane.getLayoutRoot()).getDockableIds());
            assertEquals(List.of("a"), pane.getFloatingGroups().get(0).getTabs().getDockableIds());
        });
    }

    @Test
    public void droppedDockablesCanJoinOrSplitTheHoveredGroupAndSpanThePane() {
        runFx(() -> {
            DockingContext context = context();
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            context.openDockable(pane, "b", DockingPosition.RIGHT);
            AtomicInteger nextId = new AtomicInteger();
            context.setDockableDropPredicate(event -> true);
            context.setDockableDropFactory(event -> dockable("new-" + nextId.incrementAndGet()));

            context.dropDockable(pane, dropEvent(), "a", DockingPosition.CENTER);
            DockingLayoutNode.Split root = (DockingLayoutNode.Split) pane.getLayoutRoot();
            assertEquals(List.of("a", "new-1"), ((DockingLayoutNode.Tabs) root.getChildren().get(0)).getDockableIds());
            context.dropDockable(pane, dropEvent(), "b", DockingPosition.BOTTOM);
            root = (DockingLayoutNode.Split) pane.getLayoutRoot();
            assertTrue(root.getChildren().get(1) instanceof DockingLayoutNode.Split);
            context.dropDockable(pane, dropEvent(), null, DockingPosition.TOP);
            root = (DockingLayoutNode.Split) pane.getLayoutRoot();
            assertEquals(List.of("new-3"), ((DockingLayoutNode.Tabs) root.getChildren().get(0)).getDockableIds());
            DockingLayoutNode.Split previousLayout = (DockingLayoutNode.Split) root.getChildren().get(1);
            assertEquals(List.of("a", "new-1"), ((DockingLayoutNode.Tabs) previousLayout.getChildren().get(0)).getDockableIds());
            DockingLayoutNode.Split previousRightGroup = (DockingLayoutNode.Split) previousLayout.getChildren().get(1);
            assertEquals(List.of("b"), ((DockingLayoutNode.Tabs) previousRightGroup.getChildren().get(0)).getDockableIds());
            assertEquals(List.of("new-2"), ((DockingLayoutNode.Tabs) previousRightGroup.getChildren().get(1)).getDockableIds());
            assertEquals("new-3", pane.getActiveDockable().getId());
        });
    }

    @Test
    public void rejectedOrInvalidDropsNeverCallTheFactory() {
        runFx(() -> {
            DockingContext context = context();
            DockingPane pane = context.createPane();
            AtomicInteger calls = new AtomicInteger();
            context.setDockableDropFactory(event -> {
                calls.incrementAndGet();
                return dockable("new");
            });
            assertFalse(context.canAcceptDockableDrop(dropEvent()));
            assertTrue(context.dropDockable(pane, dropEvent(), null, DockingPosition.CENTER).isEmpty());
            context.setDockableDropPredicate(event -> true);
            assertTrue(context.dropDockable(pane, dropEvent(), "missing", DockingPosition.CENTER).isEmpty());
            assertTrue(context.dropDockable(context().createPane(), dropEvent(), null, DockingPosition.CENTER).isEmpty());
            assertEquals(0, calls.get());
            assertTrue(context.getDockables().isEmpty());
        });
    }

    @Test
    public void decliningOrDuplicateFactoryResultsLeaveTheLayoutUnchanged() {
        runFx(() -> {
            DockingContext context = context();
            DockingPane pane = context.createPane();
            Dockable existing = context.openDockable(pane, "existing", DockingPosition.CENTER).orElseThrow();
            DockingLayoutNode before = pane.getLayoutRoot();
            context.setDockableDropPredicate(event -> true);
            context.setDockableDropFactory(event -> null);
            assertTrue(context.dropDockable(pane, dropEvent(), "existing", DockingPosition.RIGHT).isEmpty());
            context.setDockableDropFactory(event -> dockable("existing"));
            assertThrows(IllegalStateException.class,
                    () -> context.dropDockable(pane, dropEvent(), "existing", DockingPosition.RIGHT));
            assertEquals(before, pane.getLayoutRoot());
            assertEquals(List.of(existing), context.getDockables());
        });
    }

    @Test
    public void acceptedDragPreviewsWithoutCreatingAndDropsBeforeContentCanConsumeIt() {
        runFx(() -> {
            DockingContext context = context();
            DockingPane pane = context.createPane();
            Dockable existing = context.openDockable(pane, "existing", DockingPosition.CENTER).orElseThrow();
            layout(pane);
            Group sidebar = new Group();
            AtomicInteger creations = new AtomicInteger();
            AtomicInteger contentEvents = new AtomicInteger();
            context.setDockableDropPredicate(event -> event.getGestureSource() == sidebar);
            context.setDockableDropFactory(event -> dockable("new-" + creations.incrementAndGet()));
            existing.getContent().addEventHandler(DragEvent.ANY, event -> {
                contentEvents.incrementAndGet();
                event.consume();
            });
            Node content = existing.getContent();

            fireDrag(pane, content, sidebar, false);
            assertTrue(pane.lookup(".docking-drop-zone-preview").isVisible());
            assertEquals(0, creations.get());
            assertEquals(0, contentEvents.get());
            DragEvent dropped = fireDrag(pane, content, sidebar, true);

            assertTrue(dropped.isDropCompleted());
            assertEquals(1, creations.get());
            assertEquals(0, contentEvents.get());
            assertEquals("new-1", pane.getActiveDockable().getId());
        });
    }

    @Test
    public void maximizedPaneRejectsExternalDockingWithoutBlockingContentDragEvents() {
        runFx(() -> {
            DockingContext context = context();
            DockingPane pane = context.createPane();
            Dockable existing = context.openDockable(pane, "existing", DockingPosition.CENTER).orElseThrow();
            layout(pane);
            AtomicInteger creations = new AtomicInteger();
            AtomicInteger contentEvents = new AtomicInteger();
            context.setDockableDropPredicate(event -> true);
            context.setDockableDropFactory(event -> dockable("new-" + creations.incrementAndGet()));
            existing.getContent().addEventHandler(DragEvent.ANY, event -> contentEvents.incrementAndGet());
            pane.setMaximizedDockable(existing);
            pane.applyCss();
            pane.layout();

            fireDrag(pane, existing.getContent(), new Group(), false);
            assertFalse(pane.lookup(".docking-drop-zone-preview").isVisible());
            assertFalse(fireDrag(pane, existing.getContent(), new Group(), true).isDropCompleted());
            assertTrue(context.dropDockable(pane, dropEvent(), "existing", DockingPosition.RIGHT).isEmpty());
            assertEquals(0, creations.get());
            assertEquals(2, contentEvents.get());
            assertEquals(List.of(existing), pane.getDockables());
            assertSame(existing, pane.getMaximizedDockable());

            pane.setMaximizedDockable(null);
            assertTrue(context.dropDockable(pane, dropEvent(), "existing", DockingPosition.RIGHT).isPresent());
            assertEquals(1, creations.get());
        });
    }

    @Test
    public void unrelatedContentDragsRemainAvailableWhenDropFactoryIsConfigured() {
        runFx(() -> {
            DockingContext context = context();
            DockingPane pane = context.createPane();
            Dockable existing = context.openDockable(pane, "existing", DockingPosition.CENTER).orElseThrow();
            layout(pane);
            context.setDockableDropPredicate(event -> false);
            context.setDockableDropFactory(event -> {
                throw new AssertionError("Unrelated content drags must not create dockables");
            });
            AtomicInteger contentEvents = new AtomicInteger();
            existing.getContent().addEventHandler(DragEvent.ANY, event -> contentEvents.incrementAndGet());

            fireDrag(pane, existing.getContent(), new Group(), false);
            fireDrag(pane, existing.getContent(), new Group(), true);

            assertEquals(2, contentEvents.get());
            assertEquals(List.of(existing), pane.getDockables());
        });
    }

    @Test
    public void externalDropsWorkInEmptyPanesAndOnOuterEdgeIndicators() {
        runFx(() -> {
            DockingContext context = context();
            DockingPane pane = context.createPane();
            layout(pane);
            AtomicInteger creations = new AtomicInteger();
            context.setDockableDropPredicate(event -> true);
            context.setDockableDropFactory(event -> dockable("new-" + creations.incrementAndGet()));
            Group sidebar = new Group();
            fireDrag(pane, pane, sidebar, false);
            assertTrue(pane.lookup(".docking-drop-zone-preview").isVisible());
            assertTrue(fireDrag(pane, pane, sidebar, true).isDropCompleted());
            assertEquals("new-1", pane.getActiveDockable().getId());

            context.openDockable(pane, "other", DockingPosition.RIGHT);
            pane.getScene().getRoot().layout();
            fireDrag(pane, pane, sidebar, false);
            Node indicator = pane.lookup(".docking-pane-edge-target.pane-edge-bottom");
            assertTrue(indicator.isVisible());
            javafx.geometry.Bounds bounds = pane.sceneToLocal(indicator.localToScene(indicator.getBoundsInLocal()));
            DragEvent drop = new DragEvent(sidebar, pane, DragEvent.DRAG_DROPPED, null,
                    bounds.getCenterX(), bounds.getCenterY(), 200, 200, TransferMode.COPY, sidebar, pane,
                    new PickResult(pane, bounds.getCenterX(), bounds.getCenterY()));
            Event.fireEvent(pane, drop);

            assertTrue(drop.isDropCompleted());
            DockingLayoutNode.Split root = (DockingLayoutNode.Split) pane.getLayoutRoot();
            assertEquals(List.of("new-2"), ((DockingLayoutNode.Tabs) root.getChildren().get(1)).getDockableIds());
            assertTrue(root.getChildren().get(0) instanceof DockingLayoutNode.Split);
            assertEquals(2, creations.get());
            assertFalse(pane.lookup(".docking-drop-zone-preview").isVisible());
            assertFalse(pane.lookup(".docking-pane-edge-target.pane-edge-bottom").isVisible());
        });
    }

    private static DragEvent fireDrag(DockingPane pane, Node target, Node source, boolean dropped) {
        DragEvent event = new DragEvent(source, target, dropped ? DragEvent.DRAG_DROPPED : DragEvent.DRAG_OVER,
                null, pane.getWidth() / 2, pane.getHeight() / 2, 200, 200, TransferMode.COPY,
                source, target, new PickResult(target, pane.getWidth() / 2, pane.getHeight() / 2));
        Event.fireEvent(target, event);
        return event;
    }

    @Test
    public void externalTabStripDropsInsertAtEveryGapWithoutCreatingDuringPreview() {
        runFx(() -> {
            List<List<String>> expected = List.of(
                    List.of("new", "a", "b"), List.of("a", "new", "b"), List.of("a", "b", "new"));
            for (int gap = 0; gap <= 2; gap++) {
                DockingContext context = context();
                DockingPane pane = context.createPane();
                context.openDockable(pane, "a", DockingPosition.CENTER);
                context.openDockable(pane, "b", DockingPosition.CENTER);
                layout(pane);
                AtomicInteger calls = new AtomicInteger();
                context.setDockableDropPredicate(event -> true);
                context.setDockableDropFactory(event -> {
                    calls.incrementAndGet();
                    return dockable("new");
                });
                Node strip = pane.lookup(".docking-tab-strip");
                Node title = tabTitle(pane, gap == 2 ? "b" : "a");
                javafx.geometry.Bounds bounds = pane.sceneToLocal(title.localToScene(title.getBoundsInLocal()));
                double x = gap == 0 ? bounds.getMinX() + 1 : bounds.getMaxX() - 1;
                fireTabDrag(pane, strip, new Group(), x, bounds.getCenterY(), false);
                assertEquals(0, calls.get());
                assertNotNull(pane.lookup(".docking-tab-insertion-preview"));
                assertTrue(pane.lookup(".docking-tab-insertion-preview").isVisible());
                assertTrue(fireTabDrag(pane, strip, new Group(), x, bounds.getCenterY(), true).isDropCompleted());
                assertEquals(expected.get(gap), ((DockingLayoutNode.Tabs) pane.getLayoutRoot()).getDockableIds());
                assertEquals("new", pane.getActiveDockable().getId());
                assertEquals(1, calls.get());
                assertFalse(pane.lookup(".docking-tab-insertion-preview").isVisible());
            }
        });
    }

    @Test
    public void tabStripDropsReorderExistingTabsInBothDirections() {
        runFx(() -> {
            DockingContext context = context();
            DockingPane pane = context.createPane();
            for (String id : List.of("a", "b", "c")) {
                context.openDockable(pane, id, DockingPosition.CENTER);
            }
            layout(pane);
            Node source = tabTitle(pane, "a");
            Node last = tabTitle(pane, "c");
            javafx.geometry.Bounds bounds = pane.sceneToLocal(last.localToScene(last.getBoundsInLocal()));
            assertTrue(fireTabDrag(pane, last, source, bounds.getMaxX() - 1, bounds.getCenterY(), true).isDropCompleted());
            assertTrue("Tab strip drops must not split the group", pane.getLayoutRoot() instanceof DockingLayoutNode.Tabs);
            assertEquals(List.of("b", "c", "a"), ((DockingLayoutNode.Tabs) pane.getLayoutRoot()).getDockableIds());
            pane.applyCss();
            pane.layout();
            source = tabTitle(pane, "a");
            Node first = tabTitle(pane, "b");
            bounds = pane.sceneToLocal(first.localToScene(first.getBoundsInLocal()));
            assertTrue(fireTabDrag(pane, first, source, bounds.getMinX() + 1, bounds.getCenterY(), true).isDropCompleted());
            assertEquals(List.of("a", "b", "c"), ((DockingLayoutNode.Tabs) pane.getLayoutRoot()).getDockableIds());
            assertEquals("a", pane.getActiveDockable().getId());
        });
    }

    @Test
    public void wholeGroupsDropAtEveryGapAcrossPanesPreservingOrderAndSelection() {
        runFx(() -> {
            List<List<String>> expected = List.of(List.of("x", "y", "a", "b"),
                    List.of("a", "x", "y", "b"), List.of("a", "b", "x", "y"));
            for (int gap = 0; gap <= 2; gap++) {
                DockingContext context = context();
                DockingPane sourcePane = context.createPane();
                DockingPane targetPane = context.createPane();
                context.openDockable(sourcePane, "x", DockingPosition.CENTER);
                context.openDockable(sourcePane, "y", DockingPosition.CENTER);
                context.openDockable(targetPane, "a", DockingPosition.CENTER);
                context.openDockable(targetPane, "b", DockingPosition.CENTER);
                layout(sourcePane);
                layout(targetPane);
                Node source = tabTitle(sourcePane, "x");
                source.getProperties().put(javafx.scene.input.DataFormat
                        .lookupMimeType("application/x-gemsfx-dockable-tab-group"), true);
                Node title = tabTitle(targetPane, gap == 2 ? "b" : "a");
                javafx.geometry.Bounds bounds = targetPane.sceneToLocal(title.localToScene(title.getBoundsInLocal()));
                double x = gap == 0 ? bounds.getMinX() + 1 : bounds.getMaxX() - 1;
                fireTabDrag(targetPane, title, source, x, bounds.getCenterY(), false);
                assertTrue(targetPane.lookup(".docking-tab-insertion-preview").isVisible());
                assertTrue(fireTabDrag(targetPane, title, source, x, bounds.getCenterY(), true).isDropCompleted());
                assertEquals(expected.get(gap), ((DockingLayoutNode.Tabs) targetPane.getLayoutRoot()).getDockableIds());
                assertEquals("y", targetPane.getActiveDockable().getId());
                assertTrue(sourcePane.getLayoutRoot() instanceof DockingLayoutNode.Empty);
                assertSame(targetPane, context.getDockables().stream()
                        .filter(dockable -> dockable.getId().equals("x")).findFirst().orElseThrow().getDockingPane());
            }
        });
    }

    @Test
    public void disablingTabAreaDropsRestoresStandardDropZonesAndClearsInsertionPreview() {
        runFx(() -> {
            DockingContext context = context();
            DockingPane pane = context.createPane();
            context.openDockable(pane, "a", DockingPosition.CENTER);
            layout(pane);
            context.setDockableDropPredicate(event -> true);
            context.setDockableDropFactory(event -> dockable("new"));
            Node title = tabTitle(pane, "a");
            javafx.geometry.Bounds bounds = pane.sceneToLocal(title.localToScene(title.getBoundsInLocal()));
            fireTabDrag(pane, title, new Group(), bounds.getCenterX(), bounds.getCenterY(), false);
            assertTrue(pane.lookup(".docking-tab-insertion-preview").isVisible());
            context.setTabAreaDropEnabled(false);
            assertFalse(pane.lookup(".docking-tab-insertion-preview").isVisible());
            fireTabDrag(pane, title, new Group(), bounds.getCenterX(), bounds.getCenterY(), false);
            assertFalse(pane.lookup(".docking-tab-insertion-preview").isVisible());
            assertTrue(pane.lookup(".docking-drop-zone-preview").isVisible());
            assertTrue(fireTabDrag(pane, title, new Group(), bounds.getCenterX(), bounds.getCenterY(), true).isDropCompleted());
            assertTrue(pane.getLayoutRoot() instanceof DockingLayoutNode.Split);
        });
    }

    @Test
    public void indexedDropsValidateGapsBeforeCallingFactoryAndHonorMaximization() {
        runFx(() -> {
            DockingContext context = context();
            DockingPane pane = context.createPane();
            Dockable a = context.openDockable(pane, "a", DockingPosition.CENTER).orElseThrow();
            context.setDockableDropPredicate(event -> true);
            context.setDockableDropFactory(event -> {
                throw new AssertionError("Invalid destinations must not invoke the factory");
            });
            assertTrue(context.dropDockableAtTabIndex(pane, dropEvent(), "a", -1).isEmpty());
            assertTrue(context.dropDockableAtTabIndex(pane, dropEvent(), "a", 2).isEmpty());
            assertTrue(context.dropDockableAtTabIndex(pane, dropEvent(), "missing", 0).isEmpty());
            pane.setMaximizedDockable(a);
            assertTrue(context.dropDockableAtTabIndex(pane, dropEvent(), "a", 0).isEmpty());
            assertFalse(context.canMoveDockableToTabIndex(pane, "a", "a", 0));
            assertFalse(context.moveDockableAtTabIndex(pane, "a", "a", 0));
            assertEquals(List.of("a"), ((DockingLayoutNode.Tabs) pane.getLayoutRoot()).getDockableIds());
        });
    }

    @Test
    public void sameGroupNoOpSelectsSourceWithoutMovingAndWholeGroupCannotDropOntoItself() {
        runFx(() -> {
            DockingContext context = context();
            DockingPane pane = context.createPane();
            Dockable a = context.openDockable(pane, "a", DockingPosition.CENTER).orElseThrow();
            context.openDockable(pane, "b", DockingPosition.CENTER);
            AtomicInteger moves = new AtomicInteger();
            context.addEventHandler(DockingEvent.MOVED, event -> moves.incrementAndGet());
            assertTrue(context.moveDockableAtTabIndex(pane, "a", "a", 1));
            assertEquals(List.of("a", "b"), ((DockingLayoutNode.Tabs) pane.getLayoutRoot()).getDockableIds());
            assertSame(a, pane.getActiveDockable());
            assertEquals(0, moves.get());
            assertFalse(context.moveTabGroupAtTabIndex(pane, "a", "b", 0));
            assertFalse(context.moveDockableAtTabIndex(pane, "a", "b", 3));
        });
    }

    @Test
    public void indexedMovesBetweenGroupsCollapseSourceAndPublishFinalOrderBeforeMovedEvent() {
        runFx(() -> {
            List<List<String>> expected = List.of(
                    List.of("x", "a", "b"), List.of("a", "x", "b"), List.of("a", "b", "x"));
            for (int gap = 0; gap <= 2; gap++) {
                DockingContext context = context();
                DockingPane pane = context.createPane();
                context.openDockable(pane, "a", DockingPosition.CENTER);
                context.openDockable(pane, "b", DockingPosition.CENTER);
                context.openDockable(pane, "x", DockingPosition.RIGHT);
                AtomicInteger moves = new AtomicInteger();
                List<String> order = expected.get(gap);
                context.addEventHandler(DockingEvent.MOVED, event -> {
                    moves.incrementAndGet();
                    assertEquals(order, ((DockingLayoutNode.Tabs) pane.getLayoutRoot()).getDockableIds());
                });
                assertTrue(context.moveDockableAtTabIndex(pane, "x", "a", gap));
                assertEquals(order, ((DockingLayoutNode.Tabs) pane.getLayoutRoot()).getDockableIds());
                assertEquals("x", pane.getActiveDockable().getId());
                assertEquals(1, moves.get());
            }
        });
    }

    private static Node tabTitle(DockingPane pane, String id) {
        return pane.lookupAll(".docking-tab").stream()
                .filter(node -> id.equals(node.getProperties().get("docking.dockable-id")))
                .findFirst().orElseThrow();
    }

    private static DragEvent fireTabDrag(DockingPane pane, Node target, Node source,
                                         double x, double y, boolean dropped) {
        javafx.geometry.Point2D point = pane.localToScene(x, y);
        DragEvent event = new DragEvent(source, target, dropped ? DragEvent.DRAG_DROPPED : DragEvent.DRAG_OVER,
                null, point.getX(), point.getY(), 200, 200, TransferMode.MOVE,
                source, target, new PickResult(target, point.getX(), point.getY()));
        Event.fireEvent(target, event);
        return event;
    }
}
