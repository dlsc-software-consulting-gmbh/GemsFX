package com.dlsc.gemsfx.skins;

import com.dlsc.gemsfx.FxTestBase;
import com.dlsc.gemsfx.ContextHelpView;
import com.dlsc.gemsfx.ContextHelpView.HelpMarker;
import com.dlsc.gemsfx.util.ResourceBundleManager.BundleType;
import javafx.animation.Animation;
import javafx.animation.ParallelTransition;
import javafx.animation.Timeline;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.Reflection;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import org.junit.Test;

import java.awt.geom.Rectangle2D;
import java.text.MessageFormat;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class ContextHelpViewSkinTest extends FxTestBase {

    @Test
    public void textPropertiesCreateTemporaryMarkersAndRefreshOnShow() {
        StackPane target = new StackPane();
        Region item = new Region();
        target.getChildren().add(item);
        item.getProperties().put("CONTEXT_HELP_TITLE", "Name");
        item.getProperties().put("CONTEXT_HELP_DESCRIPTION", "Enter your name");
        item.getProperties().put("CONTEXT_HELP_URL", "https://example.com");
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            pane.showHelp(target);
            finishSnapshot(skin);
            assertEquals(1, skin.markerViewCount());
            HelpMarker marker = skin.markerViews().get(0).getMarker();
            assertEquals("Name", marker.getTitle());
            assertEquals("Enter your name", marker.getDescription());
            assertEquals("https://example.com", marker.getUrl());
            assertFalse(item.getProperties().containsKey(ContextHelpView.HELP_CONTEXT_KEY));

            item.getProperties().put("CONTEXT_HELP_TITLE", "Updated name");
            item.getProperties().remove("CONTEXT_HELP_URL");
            pane.showHelp(target);
            finishSnapshot(skin);
            HelpMarker refreshed = skin.markerViews().get(0).getMarker();
            assertEquals("Updated name", refreshed.getTitle());
            assertTrue(refreshed.getUrl() == null);
            assertEquals("Name", marker.getTitle());

            item.getProperties().put("CONTEXT_HELP_URL", 42);
            pane.showHelp(target);
            finishSnapshot(skin);
            assertTrue(skin.markerViews().get(0).getMarker().getUrl() == null);
            item.getProperties().remove("CONTEXT_HELP_DESCRIPTION");
            pane.showHelp(target);
            finishSnapshot(skin);
            assertEquals(0, skin.markerViewCount());
            pane.hideHelp();
        });
    }

    @Test
    public void explicitMarkerTakesPrecedenceOverTextProperties() {
        StackPane target = new StackPane();
        target.getProperties().put("CONTEXT_HELP_TITLE", "Fallback title");
        target.getProperties().put("CONTEXT_HELP_DESCRIPTION", "Fallback description");
        HelpMarker marker = HelpMarker.create(target).withTitle("Explicit title");
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            pane.showHelp(target);
            finishSnapshot(skin);
            assertEquals(1, skin.markerViewCount());
            assertSame(marker, skin.markerViews().get(0).getMarker());
            target.getProperties().put(ContextHelpView.HELP_CONTEXT_KEY, "not a marker");
            pane.showHelp(target);
            finishSnapshot(skin);
            assertEquals(1, skin.markerViewCount());
            assertEquals("Fallback title", skin.markerViews().get(0).getMarker().getTitle());
            pane.hideHelp();
        });
    }

    private static void finishSnapshot(TestableSkin skin) {
        Timeline animation = (Timeline) skin.activeAnimation();
        animation.stop();
        animation.getOnFinished().handle(new ActionEvent());
    }

    @Test
    public void wrappedSnapshotPaddingIsIncludedInMarkerLocation() {
        HelpMarker marker = new HelpMarker();
        ContextHelpViewSkin.MarkerView markerView = new ContextHelpViewSkin.MarkerView(
                marker, new BoundingBox(10, 20, 100, 100), new BoundingBox(15, 27, 10, 10), new Insets(20, 40, 40, 20));

        assertEquals(30, markerView.getRelativeX(1), 0);
        assertEquals(32, markerView.getRelativeY(1), 0);
    }

    @Test
    public void sharedMarkerCreatesAnAnimationForEachNode() {
        StackPane target = new StackPane();
        Region first = new Region();
        first.getStyleClass().add("target");
        first.setPrefSize(20, 20);
        Region second = new Region();
        second.getStyleClass().add("target");
        second.setPrefSize(20, 20);
        target.getChildren().addAll(first, second);
        layout(target);

        ContextHelpView control = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(control));
        HelpMarker marker = new HelpMarker();
        Timeline firstAnimation = (Timeline) invoke(() -> skin.createMarker(target, first, marker, Insets.EMPTY));
        Timeline secondAnimation = (Timeline) invoke(() -> skin.createMarker(target, second, marker, Insets.EMPTY));

        assertEquals(2, skin.markerViewCount());
        assertEquals(Duration.millis(250), firstAnimation.getTotalDuration());
        assertEquals(Duration.millis(250), secondAnimation.getTotalDuration());
    }

    @Test
    public void markerClicksReportTheirLiveNodeAndUpdateHoverAppearance() {
        StackPane target = new StackPane();
        Region first = new Region();
        Region second = new Region();
        target.getChildren().addAll(first, second);
        HelpMarker marker = HelpMarker.create(first);
        second.getProperties().put(ContextHelpView.HELP_CONTEXT_KEY, marker);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            List<ContextHelpViewSkin.MarkerView> views = skin.markerViews();
            assertEquals(2, views.size());
            views.forEach(view -> view.pseudoClassStateChanged(PseudoClass.getPseudoClass("hover"), true));
            views.forEach(Node::applyCss);
            assertTrue(views.stream().noneMatch(view -> Cursor.HAND.equals(view.getCursor())));
            assertTrue(views.stream().allMatch(view -> view.getEffect() == null));

            AtomicInteger calls = new AtomicInteger();
            pane.setOnMarkerClicked((node, clickedMarker) -> {
                assertSame(first, node);
                assertSame(marker, clickedMarker);
                calls.incrementAndGet();
            });
            views.forEach(Node::applyCss);
            assertTrue(views.stream().allMatch(view -> Cursor.HAND.equals(view.getCursor())));
            assertTrue(views.stream().allMatch(view -> view.getEffect() != null));
            views.get(0).pseudoClassStateChanged(PseudoClass.getPseudoClass("hover"), false);
            views.get(0).applyCss();
            assertTrue("The glow should only appear on hover", views.get(0).getEffect() == null);
            click(views.get(0), MouseButton.PRIMARY);
            click(views.get(0), MouseButton.SECONDARY);
            assertEquals(1, calls.get());
            assertSame(target, pane.getHelpTarget());

            pane.setOnMarkerClicked((node, clickedMarker) -> {
                assertSame(second, node);
                assertSame(marker, clickedMarker);
                calls.incrementAndGet();
            });
            click(views.get(1), MouseButton.PRIMARY);
            assertEquals(2, calls.get());
            pane.setOnMarkerClicked(null);
            views.forEach(Node::applyCss);
            assertTrue(views.stream().noneMatch(view -> Cursor.HAND.equals(view.getCursor())));
            assertTrue(views.stream().allMatch(view -> view.getEffect() == null));
            click(views.get(1), MouseButton.PRIMARY);
            assertEquals(2, calls.get());
            pane.hideHelp();
        });
    }

    @Test
    public void callbackInstalledBeforeShowingHelpCanHideIt() {
        StackPane target = new StackPane();
        HelpMarker marker = HelpMarker.create(target);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            AtomicInteger calls = new AtomicInteger();
            pane.setOnMarkerClicked((node, clickedMarker) -> {
                assertSame(target, node);
                assertSame(marker, clickedMarker);
                calls.incrementAndGet();
                pane.hideHelp();
            });
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            ContextHelpViewSkin.MarkerView view = skin.markerViews().get(0);
            view.applyCss();
            assertEquals(Cursor.HAND, view.getCursor());
            click(view, MouseButton.PRIMARY);
            assertEquals(1, calls.get());
            assertTrue(pane.getHelpTarget() == null);
        });
    }

    private static void click(Node node, MouseButton button) {
        node.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 1, 1, 1, 1, button, 1,
                false, false, false, false, false, false, false, false, false, false, null));
    }

    @Test
    public void changingContextStopsItsPreviousAnimation() {
        ContextHelpView pane = invoke(ContextHelpView::new);
        StackPane target = new StackPane();
        target.setPrefSize(100, 100);
        StackPane root = new StackPane(target, pane);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(root);

        runFx(() -> pane.showHelp(target));
        Animation previousAnimation = invoke(skin::activeAnimation);
        runFx(pane::hideHelp);

        assertEquals(Animation.Status.STOPPED, previousAnimation.getStatus());
    }

    @Test
    public void reopeningHelpRemovesOldMarkersBeforeSnapshotLayout() {
        StackPane target = new StackPane();
        Region item = new Region();
        item.setId("target");
        item.setPrefSize(100, 40);
        target.getChildren().add(item);
        ContextHelpView pane = invoke(ContextHelpView::new);
        StackPane root = new StackPane(target, pane);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(root);

        runFx(() -> {
            pane.setVisible(true);
            pane.showHelp(target);
            skin.createMarker(target, item, new HelpMarker(), Insets.EMPTY);
            assertEquals(1, skin.markerViewCount());
            pane.hideHelp();
            pane.requestLayout();
            pane.showHelp(target);
            assertEquals(0, skin.markerViewCount());
        });
    }

    @Test
    public void showHelpFindsMarkersOnRootAndDescendantsAndRefreshes() {
        StackPane target = new StackPane();
        StackPane nested = new StackPane();
        Region first = new Region();
        Region second = new Region();
        first.setPrefSize(40, 40);
        first.setMaxSize(40, 40);
        second.setPrefSize(40, 40);
        nested.getChildren().addAll(first, second);
        StackPane.setAlignment(first, Pos.TOP_LEFT);
        target.getChildren().add(nested);
        HelpMarker marker = HelpMarker.create(target).withTitle("Shared information");
        first.getProperties().put("help.context", marker);
        second.getProperties().put("help.context", "not a marker");

        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            pane.showHelp(target);
            Timeline firstShow = (Timeline) skin.activeAnimation();
            firstShow.stop();
            firstShow.getOnFinished().handle(new ActionEvent());
            assertEquals(2, skin.markerViewCount());
            Bounds targetBounds = target.localToScene(target.getLayoutBounds());
            Bounds firstBounds = first.localToScene(first.getLayoutBounds());
            assertTrue("The nested node's marker must be positioned on that node",
                    skin.hasMarkerAt(marker, firstBounds.getMinX() - targetBounds.getMinX() + firstBounds.getWidth() / 2,
                            firstBounds.getMinY() - targetBounds.getMinY() + firstBounds.getHeight() / 2));

            first.getProperties().remove("help.context");
            HelpMarker.create(second);
            pane.showHelp(target);
            Timeline secondShow = (Timeline) skin.activeAnimation();
            secondShow.stop();
            secondShow.getOnFinished().handle(new ActionEvent());
            assertEquals(2, skin.markerViewCount());
            assertEquals(1, skin.markerCountFor(marker));
            pane.hideHelp();
        });
    }

    @Test
    public void hiddenAndTransparentSubtreesDoNotContributeMarkers() {
        StackPane target = new StackPane();
        Region visible = new Region();
        HelpMarker visibleMarker = HelpMarker.create(visible);
        Region hiddenChild = new Region();
        HelpMarker hiddenMarker = HelpMarker.create(hiddenChild);
        StackPane hiddenParent = new StackPane(hiddenChild);
        hiddenParent.setVisible(false);
        Region transparentChild = new Region();
        HelpMarker transparentMarker = HelpMarker.create(transparentChild);
        StackPane transparentParent = new StackPane(transparentChild);
        transparentParent.setOpacity(0);
        target.getChildren().addAll(visible, hiddenParent, transparentParent);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));
        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            assertEquals(1, skin.markerCountFor(visibleMarker));
            assertEquals(0, skin.markerCountFor(hiddenMarker));
            assertEquals(0, skin.markerCountFor(transparentMarker));
            pane.hideHelp();
        });
    }

    @Test
    public void clippedMarkersUseTheirVisibleBoundsAndSkipFullyClippedNodes() {
        Pane target = new Pane();
        Pane clipped = new Pane();
        clipped.setManaged(false);
        clipped.resizeRelocate(100, 100, 200, 200);
        Rectangle clip = new Rectangle(50, 50);
        clip.setTranslateX(10);
        clipped.setClip(clip);
        Rectangle partial = new Rectangle(40, 10, 40, 20);
        Rectangle outside = new Rectangle(100, 10, 20, 20);
        HelpMarker partialMarker = HelpMarker.create(partial);
        HelpMarker outsideMarker = HelpMarker.create(outside);
        Pane nested = new Pane();
        nested.setManaged(false);
        nested.resize(200, 200);
        nested.setClip(new Rectangle(50, 50));
        nested.getChildren().addAll(partial, outside);
        clipped.getChildren().add(nested);
        target.getChildren().add(clipped);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));
        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            assertEquals(0, skin.markerCountFor(outsideMarker));
            assertEquals(1, skin.markerCountFor(partialMarker));
            assertTrue("The marker must point to the visible portion of the clipped node",
                    skin.hasMarkerAt(partialMarker, 145, 120));
            pane.hideHelp();
        });
    }

    @Test
    public void markersMatchTheTabShownWhenTheSnapshotWasTaken() {
        StackPane first = new StackPane();
        StackPane second = new StackPane();
        HelpMarker firstMarker = HelpMarker.create(first);
        HelpMarker secondMarker = HelpMarker.create(second);
        TabPane target = new TabPane(new Tab("First", first), new Tab("Second", second));
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        StackPane root = layout(new StackPane(target, pane));
        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            target.getSelectionModel().select(1);
            root.layout();
            animation.getOnFinished().handle(new ActionEvent());
            assertEquals(1, skin.markerCountFor(firstMarker));
            assertEquals(0, skin.markerCountFor(secondMarker));

            pane.showHelp(target);
            animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            assertEquals(0, skin.markerCountFor(firstMarker));
            assertEquals(1, skin.markerCountFor(secondMarker));
            pane.hideHelp();
        });
    }

    @Test
    public void traversalPredicatePrunesSubtreesAndCanBeCleared() {
        StackPane target = new StackPane();
        StackPane excluded = new StackPane();
        Region item = new Region();
        HelpMarker marker = HelpMarker.create(item);
        excluded.getChildren().add(item);
        target.getChildren().add(excluded);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> {
            pane.setSkin(skin);
            pane.setTraversalPredicate(node -> node != excluded);
        });
        layout(new StackPane(target, pane));
        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            assertEquals(0, skin.markerCountFor(marker));
            pane.setTraversalPredicate(null);
            pane.showHelp(target);
            animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            assertEquals(1, skin.markerCountFor(marker));
            pane.hideHelp();
        });
    }

    @Test
    public void scrollPaneViewportFiltersMarkersWhenHelpIsReopened() {
        Pane content = new Pane();
        content.setPrefSize(200, 600);
        Rectangle top = new Rectangle(10, 10, 30, 30);
        Rectangle bottom = new Rectangle(10, 550, 30, 30);
        HelpMarker topMarker = HelpMarker.create(top);
        HelpMarker bottomMarker = HelpMarker.create(bottom);
        content.getChildren().addAll(top, bottom);
        ScrollPane target = new ScrollPane(content);
        target.setMaxSize(200, 150);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        StackPane root = layout(new StackPane(target, pane));
        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            assertEquals(1, skin.markerCountFor(topMarker));
            assertEquals(0, skin.markerCountFor(bottomMarker));
            target.setVvalue(1);
            root.layout();
            pane.showHelp(target);
            animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            assertEquals(0, skin.markerCountFor(topMarker));
            assertEquals(1, skin.markerCountFor(bottomMarker));
            pane.hideHelp();
        });
    }

    @Test
    public void ancestorClipAndVisibilityConstrainTargetMarkers() {
        Pane target = new Pane();
        Rectangle item = new Rectangle(40, 10, 40, 20);
        HelpMarker marker = HelpMarker.create(item);
        target.getChildren().add(item);
        StackPane ancestor = new StackPane(target);
        Rectangle clip = new Rectangle(50, 100);
        clip.setTranslateX(10);
        ancestor.setClip(clip);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(ancestor, pane));
        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            assertEquals(1, skin.markerCountFor(marker));
            assertTrue(skin.hasMarkerAt(marker, 50, 20));
            ancestor.setVisible(false);
            pane.showHelp(target);
            animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            assertEquals(0, skin.markerCountFor(marker));
            ancestor.setVisible(true);
            ancestor.setOpacity(0);
            pane.showHelp(target);
            animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            assertEquals(0, skin.markerCountFor(marker));
            pane.hideHelp();
        });
    }

    @Test
    public void visibleChildOutsideUnclippedParentIsNotPruned() {
        Pane target = new Pane();
        Pane parent = new Pane();
        parent.setManaged(false);
        parent.resizeRelocate(850, 0, 20, 20);
        Rectangle item = new Rectangle(-830, 20, 20, 20);
        HelpMarker marker = HelpMarker.create(item);
        parent.getChildren().add(item);
        target.getChildren().add(parent);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));
        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            assertEquals(1, skin.markerCountFor(marker));
            assertTrue(skin.hasMarkerAt(marker, 30, 30));
            pane.hideHelp();
        });
    }

    @Test
    public void capturedMarkerKeepsItsPositionAndLiveNodeWhenMoved() {
        Pane target = new Pane();
        Rectangle item = new Rectangle(20, 20, 20, 20);
        HelpMarker marker = HelpMarker.create(item);
        target.getChildren().add(item);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        AtomicInteger clicks = new AtomicInteger();
        runFx(() -> {
            pane.setSkin(skin);
            pane.setOnMarkerClicked((node, clickedMarker) -> {
                assertSame(item, node);
                assertSame(marker, clickedMarker);
                clicks.incrementAndGet();
            });
        });
        layout(new StackPane(target, pane));
        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            item.setX(200);
            animation.getOnFinished().handle(new ActionEvent());
            assertTrue(skin.hasMarkerAt(marker, 30, 30));
            click(skin.markerViews().get(0), MouseButton.PRIMARY);
            assertEquals(1, clicks.get());
            pane.hideHelp();
        });
    }

    @Test
    public void markersAppearAfterSnapshotAnimation() throws InterruptedException {
        StackPane target = new StackPane();
        Region item = new Region();
        HelpMarker.create(item).withTitle("Item");
        target.getChildren().add(item);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));
        CountDownLatch completed = new CountDownLatch(1);

        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            javafx.event.EventHandler<ActionEvent> handler = animation.getOnFinished();
            animation.setOnFinished(event -> {
                handler.handle(event);
                completed.countDown();
            });
        });

        assertTrue("Snapshot animation did not finish", completed.await(5, TimeUnit.SECONDS));
        assertEquals(1, invoke(skin::markerViewCount).intValue());
        runFx(pane::hideHelp);
    }

    @Test
    public void visibleMarkerUpdatesTextAndLinkAtRuntime() {
        StackPane target = new StackPane();
        HelpMarker marker = HelpMarker.create(target);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            VBox textBox = (VBox) skin.textPane().getContent();
            assertFalse(hasVisibleLink(textBox));

            marker.withTitle("Changed title").withDescription("Changed description")
                    .withURL("https://example.com");
            assertEquals("Changed title", label(textBox, "title").getText());
            assertEquals("Changed description", label(textBox, "description").getText());
            assertTrue(hasVisibleLink(textBox));

            pane.layout();
            double initialHeight = skin.textPane().getHeight();
            marker.withDescription("A longer description that needs more space. ".repeat(20));
            pane.layout();
            assertTrue("Updated description must be given more space",
                    skin.textPane().getHeight() > initialHeight);

            marker.withURL("not a url");
            assertFalse(hasVisibleLink(textBox));
            marker.withURL("https://example.org");
            assertTrue(hasVisibleLink(textBox));
            marker.withURL(null);
            assertFalse(hasVisibleLink(textBox));
            pane.hideHelp();
        });
    }

    private static Label label(VBox textBox, String styleClass) {
        return (Label) textBox.getChildren().stream()
                .filter(node -> node.getStyleClass().contains(styleClass)).findFirst().get();
    }

    private static boolean hasVisibleLink(VBox textBox) {
        return textBox.getChildren().stream()
                .anyMatch(node -> node.getStyleClass().contains("link-icon") && node.isVisible() && node.isManaged());
    }

    @Test
    public void wrappingOptionsAreAppliedToSnapshot() {
        StackPane target = new StackPane();
        target.setStyle("-fx-background-color: red;");
        HelpMarker.create(target);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            pane.setWrapped(true);
            pane.setWrapInsets(new Insets(20, 40, 40, 20));
            pane.setWrapBorderColor(Color.BLUE);
            pane.setWrapBackgroundColor(Color.YELLOW);
            pane.showHelp(target);
            ImageView imageView = skin.imageView();
            assertEquals(target.getWidth(), imageView.getImage().getWidth(), 0);
            StackPane wrapper = (StackPane) imageView.getParent();
            assertEquals(Color.BLUE, wrapper.getBorder().getStrokes().get(0).getTopStroke());
            assertEquals(Color.YELLOW, wrapper.getBackground().getFills().get(0).getFill());
            javafx.scene.image.Image rendered = skin.renderWrapper();
            int right = 20 + (int) target.getWidth();
            int bottom = 20 + (int) target.getHeight();
            assertEquals("Left wrapping inset", Color.BLUE, rendered.getPixelReader().getColor(19, 30));
            assertEquals("Top wrapping inset", Color.BLUE, rendered.getPixelReader().getColor(30, 19));
            assertEquals("Content starts after the insets", Color.RED,
                    rendered.getPixelReader().getColor(20, 20));
            assertEquals("Content extends to its bottom-right corner", Color.RED,
                    rendered.getPixelReader().getColor(right - 1, bottom - 1));
            assertEquals("Right wrapping inset", Color.BLUE,
                    rendered.getPixelReader().getColor(right, 30));
            assertEquals("Bottom wrapping inset", Color.BLUE,
                    rendered.getPixelReader().getColor(30, bottom));
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            pane.resize(420, 360);
            pane.layout();
            Bounds imageBounds = imageView.localToScene(imageView.getLayoutBounds());
            Bounds markerBounds = skin.markerViews().get(0).localToScene(skin.markerViews().get(0).getLayoutBounds());
            assertEquals("Marker must stay centered on the screenshot after resizing",
                    imageBounds.getCenterX(), markerBounds.getCenterX(), .01);
            assertEquals(imageBounds.getCenterY(), markerBounds.getCenterY(), .01);
            pane.hideHelp();
        });
    }

    @Test
    public void wrapperBackgroundShowsThroughTransparentScreenshotAndPaintsUpdateLive() {
        StackPane target = new StackPane();
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));
        runFx(() -> {
            pane.setWrapped(true);
            pane.setWrapBorderColor(Color.BLUE);
            pane.setWrapBackgroundColor(Color.YELLOW);
            pane.showHelp(target);
            javafx.scene.image.Image screenshot = skin.imageView().getImage();
            assertEquals(0, screenshot.getPixelReader().getColor(100, 100).getOpacity(), 0);
            assertEquals(Color.YELLOW, skin.renderWrapper().getPixelReader().getColor(100, 100));
            pane.setWrapBackgroundColor(Color.GREEN);
            pane.setWrapBorderColor(Color.RED);
            javafx.scene.image.Image rendered = skin.renderWrapper();
            assertEquals(Color.GREEN, rendered.getPixelReader().getColor(100, 100));
            assertEquals(Color.RED, rendered.getPixelReader().getColor(5, 100));
            assertSame("Paint changes must not retake the screenshot", screenshot, skin.imageView().getImage());
            pane.hideHelp();
        });
    }

    @Test
    public void wrappedSnapshotCentersTargetWithOffsetInParent() {
        Region target = new Region();
        target.setManaged(false);
        target.resizeRelocate(75, 55, 200, 100);
        target.setStyle("-fx-background-color: red;");
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(new Pane(target), pane));
        runFx(() -> {
            pane.setWrapped(true);
            pane.setWrapInsets(new Insets(10));
            pane.setWrapBorderColor(Color.BLUE);
            pane.showHelp(target);
            javafx.scene.image.PixelReader pixels = skin.renderWrapper().getPixelReader();
            assertEquals(Color.BLUE, pixels.getColor(9, 60));
            assertEquals(Color.RED, pixels.getColor(10, 10));
            assertEquals(Color.RED, pixels.getColor(209, 109));
            assertEquals(Color.BLUE, pixels.getColor(210, 60));
            assertEquals(Color.BLUE, pixels.getColor(110, 9));
            assertEquals(Color.BLUE, pixels.getColor(110, 110));
            pane.hideHelp();
        });
    }

    @Test
    public void cssControlsSnapshotWrappingScaleAndReflection() {
        StackPane target = new StackPane();
        HelpMarker marker = HelpMarker.create(target);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));
        runFx(() -> {
            pane.setStyle("-fx-wrapped: true; -fx-wrap-border-color: #123456; -fx-wrap-background-color: #456789;"
                    + " -fx-wrap-insets: 5 10 15 20; -fx-snapshot-scale: 0.4;"
                    + " -fx-reflection-fraction: 0.3; -fx-reflection-top-opacity: 0.6;"
                    + " -fx-reflection-bottom-opacity: 0.2; -fx-reflection-top-offset: 7;");
            pane.applyCss();
            pane.showHelp(target);
            ImageView image = skin.imageView();
            pane.setWrapInsets(new Insets(100));
            assertEquals(target.getWidth(), image.getImage().getWidth(), 0);
            assertEquals(target.getHeight(), image.getImage().getHeight(), 0);
            StackPane wrapper = (StackPane) image.getParent();
            assertEquals(Color.web("#123456"), wrapper.getBorder().getStrokes().get(0).getTopStroke());
            assertEquals(Color.web("#456789"), wrapper.getBackground().getFills().get(0).getFill());
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            pane.layout();
            assertTrue(skin.hasMarkerAt(marker, 20 + target.getWidth() / 2, 5 + target.getHeight() / 2));
            assertEquals(320, wrapper.getWidth(), .01);
            Reflection reflection = (Reflection) wrapper.getEffect();
            assertEquals(.3, reflection.getFraction(), .001);
            assertEquals(.6, reflection.getTopOpacity(), .001);
            assertEquals(.2, reflection.getBottomOpacity(), .001);
            assertEquals(7, reflection.getTopOffset(), .001);

            pane.setStyle("-fx-snapshot-scale: 0.3; -fx-reflection-fraction: 0.1;");
            pane.applyCss();
            pane.layout();
            assertEquals(240, wrapper.getWidth(), .01);
            assertEquals(.1, reflection.getFraction(), .001);
            pane.hideHelp();
        });
    }

    @Test
    public void cssSizedAnnotationsAndPageDotsFitWithinTheView() {
        StackPane target = new StackPane();
        target.setMaxWidth(200);
        for (int i = 0; i < 12; i++) {
            Region item = new Region();
            item.setMaxSize(30, 30);
            HelpMarker.create(item).withTitle("Marker " + i)
                    .withDescription("Description with enough text to wrap.");
            target.getChildren().add(item);
            StackPane.setAlignment(item, Pos.BOTTOM_CENTER);
        }
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        StackPane root = layout(new StackPane(target, pane));
        runFx(() -> {
            root.getScene().getStylesheets().add(getClass().getResource("context-help-custom.css").toExternalForm());
            root.applyCss();
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            pane.resize(250, 360);
            pane.layout();
            assertTrue("Styled pagination must remain usable", skin.pageButton("help-next-page").getParent().isVisible());
            assertTrue("Styled dot widths must be considered", skin.pageDots().size() < 7);
            assertPadded(pane, skin.pageButton("help-next-page").getParent().getBoundsInParent());
            assertTrue("Styled page control height must be respected",
                    skin.pageButton("help-next-page").getParent().getBoundsInParent().getHeight() >= 136);
            VBox textBox = (VBox) skin.visibleTextPanes().get(0).getContent();
            assertEquals(90, label(textBox, "description").getMaxWidth(), .01);
            assertEquals(Color.web("#3498db"), label(textBox, "description").getTextFill());
            assertEquals(Color.web("#145678"), label(textBox, "title").getBackground().getFills().get(0).getFill());
            assertTrue("The snapshot effect must be replaceable", skin.imageView().getParent().getEffect() instanceof DropShadow);
            assertEquals(Color.web("#145678"), skin.markerPath().getStroke());
            assertEquals(5, skin.markerPath().getStrokeWidth(), .01);
            assertEquals(36, skin.markerViews().get(0).getWidth(), .01);
            assertEquals(30, skin.markerViews().get(0).getHeight(), .01);
            assertEquals(Color.web("#123456"), skin.markerViews().get(0).getBackground().getFills().get(0).getFill());
            for (Node node : skin.visibleHelpNodes()) {
                assertPadded(pane, node.getBoundsInParent());
                if (!node.getStyleClass().contains("help-page-controls")) {
                    assertTrue("Annotations " + node.getBoundsInParent() + " must not overlap page controls "
                                    + skin.pageButton("help-next-page").getParent().getBoundsInParent(),
                            node.getBoundsInParent().getMaxY()
                                    <= skin.pageButton("help-next-page").getParent().getBoundsInParent().getMinY());
                }
            }
            skin.pageButton("help-next-page").fire();
            pane.layout();
            assertTrue("Selected-dot styling must not hide pagination",
                    skin.pageButton("help-next-page").getParent().isVisible());
            Button firstDot = skin.pageDots().get(0);
            pane.requestLayout();
            pane.layout();
            assertSame("Unchanged styled pagination must retain its buttons", firstDot, skin.pageDots().get(0));
            Button selectedDot = skin.pageDots().stream()
                    .filter(dot -> dot.getPseudoClassStates().contains(PseudoClass.getPseudoClass("selected")))
                    .findFirst().get();
            selectedDot.setStyle("-fx-min-height: 160; -fx-pref-height: 160;");
            selectedDot.applyCss();
            pane.layout();
            assertTrue("Changing dot size must relayout pagination",
                    skin.pageButton("help-next-page").getParent().getBoundsInParent().getHeight() >= 166);
            for (Node node : skin.visibleHelpNodes()) {
                if (!node.getStyleClass().contains("help-page-controls")) {
                    assertTrue("Markers must avoid resized page controls",
                            node.getBoundsInParent().getMaxY()
                                    <= skin.pageButton("help-next-page").getParent().getBoundsInParent().getMinY());
                }
            }
            pane.hideHelp();
        });
    }

    @Test
    public void boundAndInvalidSnapshotScalesKeepLayoutUsable() {
        StackPane target = new StackPane();
        HelpMarker.create(target);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));
        runFx(() -> {
            SimpleDoubleProperty scale = new SimpleDoubleProperty(.5);
            pane.snapshotScaleProperty().bind(scale);
            pane.setStyle("-fx-snapshot-scale: 1;");
            pane.applyCss();
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            pane.layout();
            assertEquals("CSS must not override a bound property", 400, ((StackPane) skin.imageView().getParent()).getWidth(), .01);
            pane.snapshotScaleProperty().unbind();
            pane.setSnapshotScale(Double.NaN);
            pane.layout();
            assertTrue("A non-finite scale must not corrupt snapshot geometry",
                    Double.isFinite(skin.imageView().getFitWidth()) && skin.imageView().getFitWidth() > 0);
            pane.hideHelp();
        });
    }

    @Test
    public void changingConnectorStrokeInCssRelayoutsTheRoute() {
        StackPane target = new StackPane();
        Region item = new Region();
        item.setMaxSize(30, 30);
        HelpMarker.create(item).withTitle("Help").withDescription("Description");
        target.getChildren().add(item);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        StackPane root = layout(new StackPane(target, pane));
        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            root.layout();
            pane.layout();
            skin.markerPath().setStyle("-fx-stroke-width: 12;");
            skin.markerPath().applyCss();
            pane.layout();
            assertCornerStrokeAligned(skin);
            pane.hideHelp();
        });
    }

    @Test
    public void changingTitleFontInCssRelayoutsTheAnnotation() {
        StackPane target = new StackPane();
        Region item = new Region();
        item.setMaxSize(30, 30);
        HelpMarker.create(item).withTitle("Help label").withDescription("Description");
        target.getChildren().add(item);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        StackPane root = layout(new StackPane(target, pane));
        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            root.layout();
            pane.layout();
            Label title = label((VBox) skin.textPane().getContent(), "title");
            double oldWidth = skin.textPane().getWidth();
            title.setStyle("-fx-font-size: 30px;");
            title.applyCss();
            pane.layout();
            assertTrue("The annotation must resize for the larger title", skin.textPane().getWidth() > oldWidth);
            assertLineTouchesTitle(skin);
            assertCornerStrokeAligned(skin);
            pane.hideHelp();
        });
    }

    @Test
    public void markerPaddingMatchesSnapshotWhenWrappingChangesDuringAnimation() {
        StackPane target = new StackPane();
        HelpMarker marker = HelpMarker.create(target);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            pane.setWrapped(true);
            pane.showHelp(target);
            pane.setWrapped(false);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            assertTrue("Marker must retain the snapshot's wrapping offset",
                    skin.hasMarkerAt(marker, 10 + target.getLayoutBounds().getWidth() / 2,
                            10 + target.getLayoutBounds().getHeight() / 2));
            pane.hideHelp();
        });
    }

    @Test
    public void descriptionNearLeftEdgeRemainsInsideContextHelpView() {
        StackPane target = new StackPane();
        Region item = new Region();
        item.setId("target");
        item.setMaxSize(40, 40);
        target.getChildren().add(item);
        StackPane.setAlignment(item, Pos.TOP_LEFT);
        HelpMarker.create(item).withDescription("This is a longer description that wraps over several lines. "
                + "Every line must remain visible, even when the description is quite long.");
        ContextHelpView pane = invoke(ContextHelpView::new);
        StackPane root = new StackPane(target, pane);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(root);

        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            pane.layout();
            ScrollPane textPane = skin.textPane();
            assertTrue("Description extends past the left edge: " + textPane.getLayoutX(),
                    textPane.getLayoutX() >= 20);
            textPane.applyCss();
            textPane.layout();
            assertTrue("Ordinary descriptions should fit without scrolling",
                    textPane.getContent().getLayoutBounds().getHeight() <= textPane.getViewportBounds().getHeight());
        });
    }

    @Test
    public void descriptionNearBottomRightRemainsInsideContextHelpView() {
        StackPane target = new StackPane();
        Region item = new Region();
        item.setId("target");
        item.setMaxSize(40, 40);
        target.getChildren().add(item);
        StackPane.setAlignment(item, Pos.BOTTOM_RIGHT);
        HelpMarker.create(item).withDescription("A description that should stay visible near the lower right edge.");
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            pane.layout();
            ScrollPane textPane = skin.textPane();
            assertTrue("Description extends past the right edge",
                    textPane.getLayoutX() + textPane.getWidth() <= pane.getWidth());
            assertTrue("Description extends past the bottom edge",
                    textPane.getLayoutY() + textPane.getHeight() <= pane.getHeight());
        });
    }

    @Test
    public void longDescriptionCanBeScrolledWithinContextHelpView() {
        StackPane target = new StackPane();
        Region item = new Region();
        item.setId("target");
        item.setPrefSize(40, 40);
        target.getChildren().add(item);
        HelpMarker.create(item).withDescription("A long description wraps across multiple lines. ".repeat(100));
        ContextHelpView pane = invoke(ContextHelpView::new);
        StackPane root = new StackPane(target, pane);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(root);

        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            pane.layout();
            ScrollPane textPane = skin.textPane();
            textPane.applyCss();
            textPane.layout();
            assertTrue("Text pane extends below the overlay",
                    textPane.getLayoutY() + textPane.getHeight() <= pane.getHeight());
            assertTrue("Long text must be scrollable",
                    textPane.getContent().getLayoutBounds().getHeight() > textPane.getViewportBounds().getHeight());
            textPane.setVvalue(1);
            textPane.layout();
            Node viewport = textPane.lookup(".viewport");
            assertTrue("The end of the description must be reachable",
                    textPane.getContent().localToScene(textPane.getContent().getBoundsInLocal()).getMaxY()
                            <= viewport.localToScene(viewport.getBoundsInLocal()).getMaxY() + 1);
        });
    }

    @Test
    public void automaticLayoutSeparatesOverlappingAnnotations() {
        VBox target = new VBox(20);
        for (int i = 0; i < 3; i++) {
            Region item = new Region();
            item.setPrefSize(30, 30);
            item.setMaxSize(30, 30);
            HelpMarker.create(item).withTitle("Marker " + i)
                    .withDescription("Description for this marker.");
            target.getChildren().add(item);
        }
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            pane.layout();
            List<ScrollPane> textPanes = skin.visibleTextPanes();
            assertEquals(3, textPanes.size());
            for (int i = 0; i < textPanes.size(); i++) {
                for (int j = i + 1; j < textPanes.size(); j++) {
                    assertFalse("Automatic annotations must not overlap",
                            textPanes.get(i).getBoundsInParent().intersects(textPanes.get(j).getBoundsInParent()));
                }
            }
            pane.hideHelp();
        });
    }

    @Test
    public void automaticMarkerUsesAVisibleStraightOrthogonalPath() {
        StackPane target = new StackPane();
        Region item = new Region();
        item.setMaxSize(30, 30);
        HelpMarker.create(item).withTitle("Help");
        target.getChildren().add(item);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            pane.layout();
            Path path = skin.markerPath();
            assertNotNull("Automatic routing must render a path", path);
            assertTrue(path.isVisible());
            assertEquals(2, path.getElements().size());
            MoveTo start = (MoveTo) path.getElements().get(0);
            LineTo end = (LineTo) path.getElements().get(1);
            assertTrue("The line must be horizontal or vertical",
                    start.getX() == end.getX() || start.getY() == end.getY());
            pane.hideHelp();
        });
    }

    @Test
    public void automaticAnnotationForTopTargetUsesTopLane() {
        Pane target = new Pane();
        Region item = new Region();
        item.setManaged(false);
        item.resizeRelocate(300, 10, 30, 30);
        HelpMarker.create(item).withTitle("Top control")
                .withDescription("Information about this control.");
        target.getChildren().add(item);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            pane.layout();
            assertTrue("The annotation should appear above the snapshot",
                    skin.textPane().getBoundsInParent().getMaxY() <= skin.imageView().getParent().getLayoutY());
            assertLineTouchesTitle(skin);
            assertCornerStrokeAligned(skin);
            VBox textBox = (VBox) skin.textPane().getContent();
            Label description = label(textBox, "description");
            assertTrue("Top-lane descriptions need clearance from the connector",
                    description.getInsets().getLeft() >= skin.markerPath().getStrokeWidth());
            pane.hideHelp();
        });
    }

    @Test
    public void automaticCornerStrokesAlignOnSideAndBottomLanes() {
        for (double[] position : new double[][]{{10, 300}, {760, 300}, {400, 565}}) {
            Pane target = new Pane();
            Region item = new Region();
            item.setManaged(false);
            item.resizeRelocate(position[0], position[1], 30, 30);
            HelpMarker.create(item).withTitle("Control").withDescription("Short description.");
            target.getChildren().add(item);
            ContextHelpView pane = invoke(ContextHelpView::new);
            TestableSkin skin = invoke(() -> new TestableSkin(pane));
            runFx(() -> pane.setSkin(skin));
            layout(new StackPane(target, pane));

            runFx(() -> {
                pane.showHelp(target);
                Timeline animation = (Timeline) skin.activeAnimation();
                animation.stop();
                animation.getOnFinished().handle(new ActionEvent());
                pane.layout();
                skin.markerPath().setStrokeWidth(5);
                pane.requestLayout();
                pane.layout();
                assertLineTouchesTitle(skin);
                assertCornerStrokeAligned(skin);
                VBox textBox = (VBox) skin.textPane().getContent();
                Label title = label(textBox, "title");
                Label description = label(textBox, "description");
                double titleLeft = title.localToScene(title.getLayoutBounds()).getMinX();
                double textLeft = description.localToScene(description.getLayoutBounds()).getMinX()
                        + description.getInsets().getLeft();
                assertEquals("Description text must align with the title background", titleLeft, textLeft, .1);
                Bounds descriptionBounds = description.localToScene(description.getLayoutBounds());
                double stroke = skin.markerPath().getStrokeWidth() / 2;
                Rectangle2D textArea = new Rectangle2D.Double(textLeft - stroke,
                        descriptionBounds.getMinY() + description.getInsets().getTop() - stroke,
                        descriptionBounds.getWidth() - description.getInsets().getLeft()
                                - description.getInsets().getRight() + 2 * stroke,
                        descriptionBounds.getHeight() - description.getInsets().getTop()
                                - description.getInsets().getBottom() + 2 * stroke);
                Path path = skin.markerPath();
                Point2D previous = path.localToScene(((MoveTo) path.getElements().get(0)).getX(),
                        ((MoveTo) path.getElements().get(0)).getY());
                for (int i = 1; i < path.getElements().size(); i++) {
                    LineTo segment = (LineTo) path.getElements().get(i);
                    Point2D next = path.localToScene(segment.getX(), segment.getY());
                    assertFalse("The connector stroke must not overlap the description",
                            textArea.intersectsLine(previous.getX(), previous.getY(), next.getX(), next.getY()));
                    previous = next;
                }
                pane.hideHelp();
            });
        }
    }

    private static void assertCornerStrokeAligned(TestableSkin skin) {
        VBox textBox = (VBox) skin.textPane().getContent();
        Label title = label(textBox, "title");
        Bounds bounds = title.localToScene(title.getLayoutBounds());
        Path path = skin.markerPath();
        int last = path.getElements().size() - 1;
        LineTo end = (LineTo) path.getElements().get(last);
        Point2D point = path.localToScene(end.getX(), end.getY());
        Point2D previous;
        if (last == 1) {
            MoveTo start = (MoveTo) path.getElements().get(0);
            previous = path.localToScene(start.getX(), start.getY());
        } else {
            LineTo prior = (LineTo) path.getElements().get(last - 1);
            previous = path.localToScene(prior.getX(), prior.getY());
        }
        double halfStroke = path.getStrokeWidth() / 2;
        if (Math.abs(point.getX() - previous.getX()) < .01) {
            boolean left = Math.abs(point.getX() - bounds.getMinX()) < Math.abs(point.getX() - bounds.getMaxX());
            assertEquals("The line's outer edge must align with the title",
                    left ? bounds.getMinX() : bounds.getMaxX(),
                    point.getX() + (left ? -halfStroke : halfStroke), .1);
        } else {
            boolean top = Math.abs(point.getY() - bounds.getMinY()) < Math.abs(point.getY() - bounds.getMaxY());
            assertEquals("The line's outer edge must align with the title",
                    top ? bounds.getMinY() : bounds.getMaxY(),
                    point.getY() + (top ? -halfStroke : halfStroke), .1);
        }
    }

    @Test
    public void automaticLineConnectsToColoredTitleAfterTextChanges() {
        StackPane target = new StackPane();
        Region item = new Region();
        item.setMaxSize(30, 30);
        HelpMarker marker = HelpMarker.create(item).withTitle("Name")
                .withDescription("A longer description that wraps onto several lines.");
        target.getChildren().add(item);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            pane.layout();
            assertLineTouchesTitle(skin);

            marker.withTitle("A different title").withDescription("A different, longer description. ".repeat(5));
            pane.layout();
            assertLineTouchesTitle(skin);

            marker.withTitle("A very long title that wraps. ".repeat(8))
                    .withDescription("Long help text. ".repeat(100));
            pane.layout();
            assertLineTouchesTitle(skin);
            pane.hideHelp();
        });
    }

    private static void assertLineTouchesTitle(TestableSkin skin) {
        ScrollPane textPane = skin.textPane();
        textPane.applyCss();
        textPane.layout();
        VBox textBox = (VBox) textPane.getContent();
        textBox.layout();
        Label title = label(textBox, "title");
        Bounds bounds = title.localToScene(title.getLayoutBounds());
        Path path = skin.markerPath();
        LineTo end = (LineTo) path.getElements().get(path.getElements().size() - 1);
        Point2D point = path.localToScene(end.getX(), end.getY());
        double epsilon = path.getStrokeWidth() / 2 + .5;
        boolean withinX = point.getX() >= bounds.getMinX() - epsilon && point.getX() <= bounds.getMaxX() + epsilon;
        boolean withinY = point.getY() >= bounds.getMinY() - epsilon && point.getY() <= bounds.getMaxY() + epsilon;
        boolean onVerticalEdge = withinY && (Math.abs(point.getX() - bounds.getMinX()) <= epsilon
                || Math.abs(point.getX() - bounds.getMaxX()) <= epsilon);
        boolean onHorizontalEdge = withinX && (Math.abs(point.getY() - bounds.getMinY()) <= epsilon
                || Math.abs(point.getY() - bounds.getMaxY()) <= epsilon);
        assertTrue("Line endpoint " + point + " must touch title bounds " + bounds,
                onVerticalEdge || onHorizontalEdge);
        Label description = label(textBox, "description");
        Bounds descriptionBounds = description.localToScene(description.getLayoutBounds());
        double left = description.getInsets().getLeft();
        double right = description.getInsets().getRight();
        double top = description.getInsets().getTop();
        double bottom = description.getInsets().getBottom();
        Rectangle2D interior = new Rectangle2D.Double(descriptionBounds.getMinX() + left,
                descriptionBounds.getMinY() + top, Math.max(0, descriptionBounds.getWidth() - left - right),
                Math.max(0, descriptionBounds.getHeight() - top - bottom));
        MoveTo start = (MoveTo) path.getElements().get(0);
        Point2D previous = path.localToScene(start.getX(), start.getY());
        for (int i = 1; i < path.getElements().size(); i++) {
            LineTo segment = (LineTo) path.getElements().get(i);
            Point2D next = path.localToScene(segment.getX(), segment.getY());
            assertFalse("The marker line must not cross its description",
                    interior.intersectsLine(previous.getX(), previous.getY(), next.getX(), next.getY()));
            previous = next;
        }
    }

    @Test
    public void relayoutDoesNotRestartAutomaticLineAnimation() {
        StackPane target = new StackPane();
        Region item = new Region();
        item.setMaxSize(30, 30);
        HelpMarker.create(item).withTitle("Help");
        target.getChildren().add(item);
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            pane.showHelp(target);
            Timeline snapshot = (Timeline) skin.activeAnimation();
            snapshot.stop();
            snapshot.getOnFinished().handle(new ActionEvent());
            pane.layout();
            ParallelTransition markers = (ParallelTransition) skin.activeAnimation();
            markers.stop();
            markers.getOnFinished().handle(new ActionEvent());
            Animation lines = skin.activeAnimation();
            lines.pause();
            lines.jumpTo(Duration.millis(75));
            Path path = skin.markerPath();
            double offset = path.getStrokeDashOffset();
            assertTrue("The line should be partly drawn", offset > 0 && offset < path.getStrokeDashArray().get(0));
            pane.requestLayout();
            pane.layout();
            assertEquals("Relayout must preserve animation progress", offset, path.getStrokeDashOffset(), .001);
            pane.hideHelp();
        });
    }

    @Test
    public void automaticLayoutSeparatesMarkersOnTheSameTargetLocation() {
        StackPane target = new StackPane();
        for (int i = 0; i < 2; i++) {
            Region item = new Region();
            item.setMaxSize(30, 30);
            HelpMarker.create(item).withTitle("Marker " + i);
            target.getChildren().add(item);
        }
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            pane.layout();
            assertEquals("Markers with identical positions must be separated into pages",
                    1, skin.visibleTextPanes().size());
            assertTrue(skin.pageButton("help-next-page").getParent().isVisible());
            pane.hideHelp();
        });
    }

    @Test
    public void automaticLayoutPaginatesCrowdedAnnotations() {
        StackPane target = new StackPane();
        for (int i = 0; i < 12; i++) {
            Region item = new Region();
            item.setMaxSize(30, 30);
            HelpMarker.create(item).withTitle("Marker " + i)
                    .withDescription("Long help text. ".repeat(100));
            target.getChildren().add(item);
        }
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            pane.layout();
            Button next = skin.pageButton("help-next-page");
            assertTrue("Crowded help must offer additional pages", next.getParent().isVisible());
            Set<String> titles = new HashSet<>();
            int pageCount = 0;
            do {
                List<ScrollPane> visible = skin.visibleTextPanes();
                assertFalse(visible.isEmpty());
                for (int i = 0; i < visible.size(); i++) {
                    titles.add(label((VBox) visible.get(i).getContent(), "title").getText());
                    for (int j = i + 1; j < visible.size(); j++) {
                        assertFalse(visible.get(i).getBoundsInParent().intersects(visible.get(j).getBoundsInParent()));
                    }
                }
                pageCount++;
                if (next.isDisabled()) {
                    break;
                }
                next.fire();
                pane.layout();
            } while (pageCount <= 12);
            assertTrue(pageCount > 1);
            assertEquals("Every marker must be reachable", 12, titles.size());
            Button previous = skin.pageButton("help-previous-page");
            assertFalse(previous.isDisabled());
            previous.fire();
            pane.layout();
            assertFalse(next.isDisabled());

            pane.resize(420, 360);
            pane.requestLayout();
            pane.layout();
            while (!previous.isDisabled()) {
                previous.fire();
                pane.layout();
            }
            titles.clear();
            do {
                for (ScrollPane textPane : skin.visibleTextPanes()) {
                    Bounds bounds = textPane.getBoundsInParent();
                    assertTrue(bounds.getMinX() >= 0 && bounds.getMaxX() <= pane.getWidth());
                    assertTrue(bounds.getMinY() >= 0 && bounds.getMaxY() <= pane.getHeight());
                    titles.add(label((VBox) textPane.getContent(), "title").getText());
                }
                if (next.isDisabled()) {
                    break;
                }
                next.fire();
                pane.layout();
            } while (titles.size() < 12);
            assertEquals("All markers must remain reachable after resizing", 12, titles.size());
            pane.hideHelp();
        });
    }

    @Test
    public void pageControlsUseNavigableDotsAndArrowButtons() {
        StackPane target = new StackPane();
        for (int i = 0; i < 12; i++) {
            Region item = new Region();
            item.setMaxSize(30, 30);
            HelpMarker.create(item).withTitle("Marker " + i);
            target.getChildren().add(item);
        }
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            pane.layout();
            Button previous = skin.pageButton("help-previous-page");
            Button next = skin.pageButton("help-next-page");
            assertEquals("Pagination controls need space below them", 20,
                    pane.getHeight() - previous.getParent().getBoundsInParent().getMaxY(), .01);
            assertNotNull("Previous page should use an arrow icon", previous.getGraphic());
            assertNotNull("Next page should use an arrow icon", next.getGraphic());
            assertTrue(previous.getText() == null || previous.getText().isEmpty());
            assertTrue(next.getText() == null || next.getText().isEmpty());
            assertEquals(BundleType.CONTEXT_HELP_VIEW.getString("accessible.text.previous-page"), previous.getAccessibleText());
            assertEquals(BundleType.CONTEXT_HELP_VIEW.getString("accessible.text.next-page"), next.getAccessibleText());
            assertNotNull(previous.getTooltip());
            assertNotNull(next.getTooltip());
            assertTrue(previous.isDisabled());
            assertFalse(next.isDisabled());
            List<Button> dots = skin.pageDots();
            assertEquals("Many pages should use a bounded dot window", 7, dots.size());
            assertTrue(dots.get(0).getPseudoClassStates().contains(PseudoClass.getPseudoClass("selected")));
            assertEquals(MessageFormat.format(BundleType.CONTEXT_HELP_VIEW.getString("accessible.text.page"), 6, 12),
                    dots.get(5).getAccessibleText());
            dots.get(5).fire();
            pane.layout();
            assertEquals("Marker 5", label((VBox) skin.visibleTextPanes().get(0).getContent(), "title").getText());
            dots = skin.pageDots();
            assertEquals(7, dots.size());
            assertEquals(1, dots.stream().filter(dot -> dot.getPseudoClassStates()
                    .contains(PseudoClass.getPseudoClass("selected"))).count());
            assertEquals(MessageFormat.format(BundleType.CONTEXT_HELP_VIEW.getString("accessible.text.current-page"), 6, 12),
                    dots.get(3).getAccessibleText());
            pane.requestLayout();
            pane.layout();
            assertSame("Unchanged dot windows should retain their buttons", dots.get(3), skin.pageDots().get(3));

            pane.resize(140, 360);
            pane.requestLayout();
            pane.layout();
            assertTrue("Dots must fit a narrow overlay", skin.pageDots().size() < 7);
            Bounds controls = previous.getParent().getBoundsInParent();
            assertTrue("Pagination controls must remain inside the overlay",
                    controls.getMinX() >= 0 && controls.getMaxX() <= pane.getWidth());
            next.fire();
            pane.layout();
            assertEquals("Marker 6", label((VBox) skin.visibleTextPanes().get(0).getContent(), "title").getText());
            while (!next.isDisabled()) {
                next.fire();
                pane.layout();
            }
            assertEquals("Marker 11", label((VBox) skin.visibleTextPanes().get(0).getContent(), "title").getText());
            assertFalse(previous.isDisabled());
            previous.fire();
            pane.layout();
            assertFalse(next.isDisabled());
            pane.hideHelp();
        });
    }

    @Test
    public void pageControlsAreHiddenForOnePage() {
        StackPane target = new StackPane();
        HelpMarker.create(target).withTitle("Only marker");
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));
        runFx(() -> {
            pane.showHelp(target);
            pane.layout();
            assertFalse(skin.pageButton("help-next-page").getParent().isVisible());
            pane.hideHelp();
        });
    }

    @Test
    public void contentKeepsPaddingAcrossPagesAndResizes() {
        Pane target = new Pane();
        for (double[] position : new double[][]{{0, 0}, {770, 0}, {0, 570}, {770, 570}}) {
            Region item = new Region();
            item.setManaged(false);
            item.resizeRelocate(position[0], position[1], 30, 30);
            HelpMarker.create(item).withTitle("Corner").withDescription("A longer description. ".repeat(10));
            target.getChildren().add(item);
        }
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));
        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            for (double[] size : new double[][]{{800, 600}, {420, 360}, {140, 180}}) {
                pane.resize(size[0], size[1]);
                pane.requestLayout();
                pane.layout();
                Button previous = skin.pageButton("help-previous-page");
                Button next = skin.pageButton("help-next-page");
                while (!previous.isDisabled()) {
                    previous.fire();
                    pane.layout();
                }
                int count = 0;
                do {
                    ImageView image = skin.imageView();
                    assertPadded(pane, image.getParent().getBoundsInParent());
                    if (size[0] == 140) {
                        assertTrue("The screenshot must shrink to leave room for marker handles",
                                image.getFitWidth() <= 77);
                    }
                    for (Node node : skin.visibleHelpNodes()) {
                        assertPadded(pane, node.getBoundsInParent());
                    }
                    count += skin.visibleTextPanes().size();
                    if (next.isDisabled()) {
                        break;
                    }
                    next.fire();
                    pane.layout();
                } while (count <= 4);
                assertEquals("Every marker must remain reachable", 4, count);
            }
            pane.hideHelp();
        });
    }

    @Test
    public void helpContentReturnsAfterViewBecomesTooSmall() {
        StackPane target = new StackPane();
        HelpMarker.create(target).withTitle("Help");
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));
        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            pane.layout();
            pane.resize(35, 35);
            pane.layout();
            assertFalse("The screenshot must be hidden when there is no padded area", skin.imageView().getParent().isVisible());
            assertTrue("Markers must be hidden when there is no padded area", skin.visibleHelpNodes().isEmpty());
            pane.resize(63, 180);
            pane.layout();
            assertFalse("The screenshot needs space beyond the marker handle", skin.imageView().getParent().isVisible());
            pane.resize(800, 600);
            pane.layout();
            assertTrue("The screenshot must return after resizing", skin.imageView().getParent().isVisible());
            assertEquals("The marker must return after resizing", 1, skin.visibleTextPanes().size());
            pane.hideHelp();
        });
    }

    @Test
    public void paginatedHelpHidesWhenNavigationCannotFit() {
        StackPane target = new StackPane();
        for (int i = 0; i < 2; i++) {
            Region item = new Region();
            item.setMaxSize(30, 30);
            HelpMarker.create(item).withTitle("Marker " + i);
            target.getChildren().add(item);
        }

        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));
        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            pane.layout();
            pane.resize(85, 180);
            pane.layout();
            assertFalse("The screenshot must be hidden if navigation cannot fit", skin.imageView().getParent().isVisible());
            assertTrue("No help content should be shown without working navigation", skin.visibleHelpNodes().isEmpty());
            pane.resize(140, 180);
            pane.layout();
            assertTrue(skin.imageView().getParent().isVisible());
            assertTrue(skin.pageButton("help-next-page").getParent().isVisible());
            pane.hideHelp();
        });
    }

    @Test
    public void resizingDuringMarkerAnimationDoesNotLeaveRestoredHelpTransparent() {
        StackPane target = new StackPane();
        HelpMarker.create(target).withTitle("Help");
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));
        runFx(() -> {
            pane.showHelp(target);
            Timeline snapshot = (Timeline) skin.activeAnimation();
            snapshot.stop();
            snapshot.getOnFinished().handle(new ActionEvent());
            pane.layout();
            ParallelTransition markers = (ParallelTransition) skin.activeAnimation();
            markers.stop();
            pane.resize(35, 35);
            pane.layout();
            markers.getOnFinished().handle(new ActionEvent());
            pane.resize(800, 600);
            pane.layout();
            assertEquals(1, skin.markerViews().get(0).getOpacity(), 0);
            assertEquals(1, skin.markerPath().getOpacity(), 0);
            assertEquals(1, skin.textPane().getOpacity(), 0);
            pane.hideHelp();
        });
    }

    @Test
    public void resizeDuringSnapshotAnimationHidesAndRestoresScreenshot() {
        StackPane target = new StackPane();
        HelpMarker.create(target).withTitle("Help");
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));
        runFx(() -> {
            pane.showHelp(target);
            assertEquals(Animation.Status.RUNNING, skin.activeAnimation().getStatus());
            assertPadded(pane, skin.imageView().getParent().getBoundsInParent());
            pane.resize(35, 35);
            pane.layout();
            assertFalse(skin.imageView().getParent().isVisible());
            pane.resize(800, 600);
            pane.layout();
            assertTrue(skin.imageView().getParent().isVisible());
            pane.hideHelp();
        });
    }

    private static void assertPadded(ContextHelpView pane, Bounds bounds) {
        assertTrue("Left padding: " + bounds, bounds.getMinX() >= 19.99);
        assertTrue("Top padding: " + bounds, bounds.getMinY() >= 19.99);
        assertTrue("Right padding: " + bounds, bounds.getMaxX() <= pane.getWidth() - 19.99);
        assertTrue("Bottom padding: " + bounds, bounds.getMaxY() <= pane.getHeight() - 19.99);
    }

    @Test
    public void animatedAutomaticMarkersRemainVisibleWhenChangingPages() throws InterruptedException {
        StackPane target = new StackPane();
        for (int i = 0; i < 2; i++) {
            Region item = new Region();
            item.setMaxSize(30, 30);
            HelpMarker.create(item).withTitle("Marker " + i);
            target.getChildren().add(item);
        }
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));
        CountDownLatch displayed = new CountDownLatch(1);

        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            javafx.event.EventHandler<ActionEvent> handler = animation.getOnFinished();
            animation.setOnFinished(event -> {
                handler.handle(event);
                ScrollPane textPane = skin.textPane();
                textPane.opacityProperty().addListener((observable, oldValue, newValue) -> {
                    if (newValue.doubleValue() >= .99) {
                        displayed.countDown();
                    }
                });
            });
        });

        assertTrue("Automatic annotation animation did not finish", displayed.await(5, TimeUnit.SECONDS));
        runFx(() -> {
            assertEquals(1, skin.visibleTextPanes().size());
            skin.pageButton("help-next-page").fire();
            pane.layout();
            assertEquals(1, skin.visibleTextPanes().size());
            assertEquals(1, skin.visibleTextPanes().get(0).getOpacity(), 0);
            pane.hideHelp();
        });
    }

    @Test
    public void repaginationMakesNewlyVisibleMarkersOpaque() {
        Pane target = new Pane();
        List<HelpMarker> markers = new java.util.ArrayList<>();
        for (int i = 0; i < 10; i++) {
            Region item = new Region();
            item.setManaged(false);
            item.resizeRelocate(40 + (i % 5) * 130, 40 + (i / 5) * 200, 30, 30);
            markers.add(HelpMarker.create(item).withTitle("Marker " + i)
                    .withDescription("Long help text. ".repeat(100)));
            target.getChildren().add(item);
        }
        ContextHelpView pane = invoke(ContextHelpView::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            pane.showHelp(target);
            Timeline animation = (Timeline) skin.activeAnimation();
            animation.stop();
            animation.getOnFinished().handle(new ActionEvent());
            pane.layout();
            int originallyVisible = skin.visibleTextPanes().size();
            markers.forEach(marker -> marker.withDescription("Short"));
            pane.layout();
            List<ScrollPane> visible = skin.visibleTextPanes();
            assertTrue("Shorter descriptions should allow more markers on the page",
                    visible.size() > originallyVisible);
            for (ScrollPane textPane : visible) {
                assertEquals("Visible text must not remain transparent after repagination",
                        1, textPane.getOpacity(), 0);
            }
            pane.hideHelp();
        });
    }

    private static class TestableSkin extends ContextHelpViewSkin {

        TestableSkin(ContextHelpView control) {
            super(control);
            // Layout fixtures use bare screenshots unless a test enables wrapping.
            control.setWrapped(false);
        }

        javafx.scene.image.Image renderWrapper() {
            StackPane wrapper = (StackPane) imageView().getParent();
            Node clip = wrapper.getClip();
            javafx.scene.effect.Effect effect = wrapper.getEffect();
            boolean visible = getSkinnable().isVisible();
            getSkinnable().setVisible(true);
            wrapper.setClip(null);
            wrapper.setEffect(null);
            try {
                return wrapper.snapshot(null, null);
            } finally {
                wrapper.setClip(clip);
                wrapper.setEffect(effect);
                getSkinnable().setVisible(visible);
            }
        }

        int markerViewCount() {
            return (int) getChildren().stream()
                    .filter(node -> node.getStyleClass().contains("marker-view"))
                    .count();
        }

        List<MarkerView> markerViews() {
            return getChildren().stream().filter(MarkerView.class::isInstance)
                    .map(MarkerView.class::cast).collect(Collectors.toList());
        }

        int markerCountFor(HelpMarker marker) {
            return (int) getChildren().stream()
                    .filter(node -> node instanceof MarkerView)
                    .map(node -> (MarkerView) node)
                    .filter(view -> view.getMarker() == marker)
                    .count();
        }

        boolean hasMarkerAt(HelpMarker marker, double x, double y) {
            return getChildren().stream()
                    .filter(node -> node instanceof MarkerView)
                    .map(node -> (MarkerView) node)
                    .anyMatch(view -> view.getMarker() == marker
                            && Math.abs(view.getRelativeX(1) - x) < .01
                            && Math.abs(view.getRelativeY(1) - y) < .01);
        }

        ImageView imageView() {
            return (ImageView) getSkinnable().lookup(".snapshot-image");
        }

        Path markerPath() {
            return (Path) getChildren().stream().filter(node -> node instanceof Path)
                    .findFirst().orElse(null);
        }

        ScrollPane textPane() {
            return (ScrollPane) getChildren().stream()
                    .filter(node -> node.getStyleClass().contains("text-scroll-pane"))
                    .findFirst().get();
        }

        List<ScrollPane> visibleTextPanes() {
            return getChildren().stream()
                    .filter(node -> node.getStyleClass().contains("text-scroll-pane") && node.isVisible())
                    .map(node -> (ScrollPane) node).collect(Collectors.toList());
        }

        List<Node> visibleHelpNodes() {
            return getChildren().stream()
                    .filter(Node::isVisible)
                    .filter(node -> node instanceof MarkerView || node instanceof Path
                            || node.getStyleClass().contains("text-scroll-pane")
                            || node.getStyleClass().contains("help-page-controls"))
                    .collect(Collectors.toList());
        }

        Button pageButton(String styleClass) {
            return getChildren().stream()
                    .filter(node -> node.getStyleClass().contains("help-page-controls"))
                    .map(node -> (javafx.scene.layout.HBox) node)
                    .flatMap(box -> box.getChildren().stream())
                    .filter(node -> node.getStyleClass().contains(styleClass))
                    .map(node -> (Button) node).findFirst().get();
        }

        List<Button> pageDots() {
            return getChildren().stream()
                    .filter(node -> node.getStyleClass().contains("help-page-controls"))
                    .map(node -> (HBox) node)
                    .flatMap(box -> box.getChildren().stream())
                    .filter(node -> node.getStyleClass().contains("help-page-dots"))
                    .map(node -> (HBox) node)
                    .flatMap(box -> box.getChildren().stream())
                    .map(node -> (Button) node).collect(Collectors.toList());
        }

        Animation activeAnimation() {
            return getActiveAnimation();
        }
    }
}
