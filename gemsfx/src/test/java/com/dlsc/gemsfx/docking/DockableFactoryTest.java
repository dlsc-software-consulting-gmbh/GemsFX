package com.dlsc.gemsfx.docking;

import com.dlsc.gemsfx.FxTestBase;
import javafx.geometry.HPos;
import javafx.geometry.VPos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.Assert.*;

public class DockableFactoryTest extends FxTestBase {

    private static Dockable dockable(String id) {
        return new Dockable(id, id, new Label(id));
    }

    @Test
    public void openingPassesDestinationPaneButReopeningAndMovingDoNotRecreate() {
        runFx(() -> {
            Map<String, DockingPane> destinations = new LinkedHashMap<>();
            DockingContext context = new DockingContext((pane, id) -> {
                assertNotNull("The factory must receive the destination pane", pane);
                assertNull(destinations.put(id, pane));
                return Optional.of(dockable(id));
            }, pane -> {
                throw new AssertionError("Opening or moving must not create a window");
            });
            DockingPane first = context.createPane();
            DockingPane second = context.createPane();
            Dockable a = context.openDockable(first, "a", DockingPosition.CENTER).orElseThrow();
            context.openDockable(second, "b", DockingPosition.CENTER);

            assertEquals(Map.of("a", first, "b", second), destinations);
            assertSame(a, context.openDockable(second, "a", DockingPosition.CENTER).orElseThrow());
            assertSame(first, a.getDockingPane());
            assertTrue(second.moveDockable("a", "b", DockingPosition.CENTER));
            assertSame(second, a.getDockingPane());
            assertEquals(2, destinations.size());
        });
    }

    @Test
    public void restoringPassesActualPrimaryAndFloatingPanesIncludingInternalGroups() {
        runFx(() -> {
            for (boolean mounted : List.of(false, true)) {
                Map<String, DockingPane> destinations = new LinkedHashMap<>();
                List<Stage> stages = new ArrayList<>();
                DockingContext context = new DockingContext((pane, id) -> {
                    assertNotNull("Restoration must supply the actual destination pane", pane);
                    assertNull(destinations.put(id, pane));
                    return Optional.of(dockable(id));
                }, pane -> {
                    assertSame(destinations.get("window"), pane);
                    Stage stage = new Stage();
                    stage.setScene(new Scene(new StackPane(pane), 320, 240));
                    stages.add(stage);
                    return stage;
                });
                List<DockingPane> createdPanes = new ArrayList<>();
                context.setPaneFactory(owner -> {
                    DockingPane pane = new DockingPane(owner);
                    createdPanes.add(pane);
                    return pane;
                });
                DockingPane primary = mounted ? context.createPane() : null;
                if (primary != null) {
                    layout(primary);
                }
                DockingFloatingGroup internal = new DockingFloatingGroup(
                        new DockingLayoutNode.Tabs(List.of("internal"), "internal"),
                        HPos.LEFT, VPos.TOP, 10, 20, 200, 150);
                DockingLayout saved = new DockingLayout("main", List.of(
                        new DockingLayout.PaneLayout("window",
                                new DockingLayoutNode.Tabs(List.of("window"), "window"),
                                new DockingLayout.StageBounds(10, 20, 320, 240)),
                        new DockingLayout.PaneLayout("main",
                                new DockingLayoutNode.Tabs(List.of("main"), "main"),
                                null, List.of(internal))));
                try {
                    context.restoreLayout(saved);

                    assertEquals(2, createdPanes.size());
                    assertEquals(3, destinations.size());
                    assertSame(destinations.get("main"), destinations.get("internal"));
                    assertNotSame(destinations.get("main"), destinations.get("window"));
                    if (mounted) {
                        assertSame(primary, destinations.get("main"));
                    }
                    for (Dockable dockable : context.getDockables()) {
                        assertSame(destinations.get(dockable.getId()), dockable.getDockingPane());
                        assertSame(context, dockable.getDockingPane().getDockingContext());
                    }
                    assertTrue(destinations.get("internal").isDockableFloating("internal"));
                } finally {
                    stages.forEach(Stage::close);
                }
            }
        });
    }
}
