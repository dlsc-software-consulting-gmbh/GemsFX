package com.dlsc.gemsfx.skins;

import com.dlsc.gemsfx.FxTestBase;
import com.dlsc.gemsfx.help.HelpPane;
import com.dlsc.gemsfx.help.HelpPane.HelpMarker;
import com.dlsc.gemsfx.help.HelpPane.HelpMarker.Direction;
import javafx.animation.Animation;
import javafx.animation.Timeline;
import javafx.event.ActionEvent;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import org.junit.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HelpPaneSkinTest extends FxTestBase {

    @Test
    public void wrappedSnapshotPaddingIsIncludedInMarkerLocation() {
        HelpMarker marker = new HelpMarker().withHandleLocation(Pos.TOP_LEFT);
        HelpPaneSkin.MarkerView markerView = new HelpPaneSkin.MarkerView(
                marker, new BoundingBox(10, 20, 100, 100), new BoundingBox(15, 27, 10, 10), true);

        assertEquals(25, markerView.getRelativeX(1), 0);
        assertEquals(27, markerView.getRelativeY(1), 0);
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

        HelpPane control = invoke(HelpPane::new);
        TestableSkin skin = invoke(() -> new TestableSkin(control));
        HelpMarker marker = new HelpMarker();
        Timeline firstAnimation = (Timeline) invoke(() -> skin.createMarker(target, first, marker, false));
        Timeline secondAnimation = (Timeline) invoke(() -> skin.createMarker(target, second, marker, false));

        assertEquals(2, skin.markerViewCount());
        assertEquals(2, firstAnimation.getKeyFrames().size());
        assertEquals(2, secondAnimation.getKeyFrames().size());
        invoke(() -> {
            skin.layoutMarkerViews();
            return null;
        });
    }

    @Test
    public void changingContextStopsItsPreviousAnimation() {
        HelpPane pane = invoke(HelpPane::new);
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
        HelpPane pane = invoke(HelpPane::new);
        StackPane root = new StackPane(target, pane);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(root);

        runFx(() -> {
            pane.setVisible(true);
            pane.showHelp(target);
            skin.createMarker(target, item, new HelpMarker(), false);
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

        HelpPane pane = invoke(HelpPane::new);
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
    public void markersAppearAfterSnapshotAnimation() throws InterruptedException {
        StackPane target = new StackPane();
        Region item = new Region();
        HelpMarker.create(item).withTitle("Item");
        target.getChildren().add(item);
        HelpPane pane = invoke(HelpPane::new);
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
        HelpPane pane = invoke(HelpPane::new);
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

            skin.layoutMarkerViews();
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
        HelpPane pane = invoke(HelpPane::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            pane.setWrapped(true);
            pane.setWrapPaint(Color.BLUE);
            pane.showHelp(target);
            ImageView imageView = skin.imageView();
            assertEquals((int) target.getLayoutBounds().getWidth() + 60, imageView.getImage().getWidth(), 0);
            assertEquals(Color.BLUE, imageView.getImage().getPixelReader().getColor(0, 0));
            pane.hideHelp();
        });
    }

    @Test
    public void markerPaddingMatchesSnapshotWhenWrappingChangesDuringAnimation() {
        StackPane target = new StackPane();
        HelpMarker marker = HelpMarker.create(target).withHandleLocation(Pos.TOP_LEFT);
        HelpPane pane = invoke(HelpPane::new);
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
                    skin.hasMarkerAt(marker, 20, 20));
            pane.hideHelp();
        });
    }

    @Test
    public void descriptionNearLeftEdgeRemainsInsideHelpPane() {
        StackPane target = new StackPane();
        Region item = new Region();
        item.setId("target");
        item.setMaxSize(40, 40);
        target.getChildren().add(item);
        StackPane.setAlignment(item, Pos.TOP_LEFT);
        HelpPane pane = invoke(HelpPane::new);
        StackPane root = new StackPane(target, pane);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(root);

        runFx(() -> {
            pane.showHelp(target);
            HelpMarker marker = new HelpMarker()
                    .withTextLocation(Side.LEFT)
                    .withDescription("This is a longer description that wraps over several lines. "
                            + "Every line must remain visible, even when the description is quite long.");
            skin.createMarker(target, item, marker, false);
            skin.layoutMarkerViews();
            ScrollPane textPane = skin.textPane();
            assertTrue("Description extends past the left edge: " + textPane.getLayoutX(),
                    textPane.getLayoutX() >= 0);
            textPane.applyCss();
            textPane.layout();
            assertTrue("Ordinary descriptions should fit without scrolling",
                    textPane.getContent().getLayoutBounds().getHeight() <= textPane.getViewportBounds().getHeight());
        });
    }

    @Test
    public void descriptionNearBottomRightRemainsInsideHelpPane() {
        StackPane target = new StackPane();
        Region item = new Region();
        item.setId("target");
        item.setMaxSize(40, 40);
        target.getChildren().add(item);
        StackPane.setAlignment(item, Pos.BOTTOM_RIGHT);
        HelpPane pane = invoke(HelpPane::new);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(new StackPane(target, pane));

        runFx(() -> {
            pane.showHelp(target);
            skin.createMarker(target, item, new HelpMarker()
                    .withLineDirection(Direction.RIGHT)
                    .withDescription("A description that should stay visible near the lower right edge."), false);
            skin.layoutMarkerViews();
            ScrollPane textPane = skin.textPane();
            assertTrue("Description extends past the right edge",
                    textPane.getLayoutX() + textPane.getWidth() <= pane.getWidth());
            assertTrue("Description extends past the bottom edge",
                    textPane.getLayoutY() + textPane.getHeight() <= pane.getHeight());
        });
    }

    @Test
    public void longDescriptionCanBeScrolledWithinHelpPane() {
        StackPane target = new StackPane();
        Region item = new Region();
        item.setId("target");
        item.setPrefSize(40, 40);
        target.getChildren().add(item);
        HelpPane pane = invoke(HelpPane::new);
        StackPane root = new StackPane(target, pane);
        TestableSkin skin = invoke(() -> new TestableSkin(pane));
        runFx(() -> pane.setSkin(skin));
        layout(root);

        runFx(() -> {
            pane.showHelp(target);
            skin.createMarker(target, item, new HelpMarker()
                    .withDescription("A long description wraps across multiple lines. ".repeat(100)), false);
            skin.layoutMarkerViews();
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

    private static class TestableSkin extends HelpPaneSkin {

        TestableSkin(HelpPane control) {
            super(control);
        }

        int markerViewCount() {
            return (int) getChildren().stream()
                    .filter(node -> node.getStyleClass().contains("marker-view"))
                    .count();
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
            return (ImageView) getChildren().stream()
                    .filter(node -> node instanceof ImageView)
                    .findFirst().get();
        }

        ScrollPane textPane() {
            return (ScrollPane) getChildren().stream()
                    .filter(node -> node.getStyleClass().contains("text-scroll-pane"))
                    .findFirst().get();
        }

        void layoutMarkerViews() {
            getChildren().stream()
                    .filter(node -> node instanceof MarkerView)
                    .map(node -> (MarkerView) node)
                    .forEach(this::layoutMarker);
        }

        Animation activeAnimation() {
            return getActiveAnimation();
        }
    }
}
