package com.dlsc.gemsfx.skins;

import com.dlsc.gemsfx.FxTestBase;
import com.dlsc.gemsfx.help.HelpPane;
import com.dlsc.gemsfx.help.HelpPane.HelpContext;
import com.dlsc.gemsfx.help.HelpPane.HelpMarker;
import com.dlsc.gemsfx.help.HelpPane.HelpMarker.Direction;
import javafx.animation.Animation;
import javafx.animation.Timeline;
import javafx.geometry.BoundingBox;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import org.junit.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class HelpPaneSkinTest extends FxTestBase {

    @Test
    public void wrappedSnapshotPaddingIsIncludedInMarkerLocation() {
        HelpMarker marker = HelpMarker.create().setHandleLocation(Pos.TOP_LEFT);
        HelpPaneSkin.MarkerView markerView = new HelpPaneSkin.MarkerView(
                marker, new BoundingBox(10, 20, 100, 100), new BoundingBox(15, 27, 10, 10), true);

        assertEquals(25, markerView.getRelativeX(1), 0);
        assertEquals(27, markerView.getRelativeY(1), 0);
    }

    @Test
    public void selectorCreatesAnAnimatedMarkerForEveryMatch() {
        StackPane target = new StackPane();
        Region first = new Region();
        first.getStyleClass().add("target");
        first.setPrefSize(20, 20);
        Region second = new Region();
        second.getStyleClass().add("target");
        second.setPrefSize(20, 20);
        target.getChildren().addAll(first, second);
        layout(target);

        HelpPane control = invoke(() -> {
            HelpPane pane = new HelpPane();
            pane.setContext(contextFor(null));
            return pane;
        });
        TestableSkin skin = invoke(() -> new TestableSkin(control));
        Timeline animation = (Timeline) invoke(() ->
                skin.createMarker(target, HelpMarker.create().setSelector(".target")));

        assertEquals(2, skin.markerViewCount());
        assertEquals(4, animation.getKeyFrames().size());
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

        runFx(() -> pane.setContext(contextFor(target)));
        Animation previousAnimation = invoke(skin::activeAnimation);
        runFx(() -> pane.setContext(null));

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
            pane.setContext(contextFor(target));
            skin.createMarker(target, HelpMarker.create().setSelector("#target"));
            assertEquals(1, skin.markerViewCount());
            pane.setContext(null);
            pane.requestLayout();
            pane.setContext(contextFor(target));
            assertEquals(0, skin.markerViewCount());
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
            pane.setContext(contextFor(target));
            HelpMarker marker = HelpMarker.create().setSelector("#target")
                    .setTextLocation(Side.LEFT)
                    .setDescription("This is a longer description that wraps over several lines. "
                            + "Every line must remain visible, even when the description is quite long.");
            skin.createMarker(target, marker);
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
            pane.setContext(contextFor(target));
            skin.createMarker(target, HelpMarker.create().setSelector("#target")
                    .setLineDirection(Direction.RIGHT)
                    .setDescription("A description that should stay visible near the lower right edge."));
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
            pane.setContext(contextFor(target));
            skin.createMarker(target, HelpMarker.create().setSelector("#target")
                    .setDescription("A long description wraps across multiple lines. ".repeat(100)));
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

    private static HelpContext contextFor(Node target) {
        return new HelpContext() {
            @Override
            public Node getHelpTargetNode() {
                return target;
            }

            @Override
            public List<HelpMarker> getHelpMarkers() {
                return Collections.emptyList();
            }
        };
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
