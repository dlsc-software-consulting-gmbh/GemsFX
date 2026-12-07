package com.dlsc.gemsfx.skins;

import com.dlsc.gemsfx.help.HelpPane;
import com.dlsc.gemsfx.help.HelpPane.HelpContext;
import com.dlsc.gemsfx.help.HelpPane.HelpMarker;
import com.dlsc.gemsfx.help.HelpPane.HelpMarker.Direction;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.Timeline;
import javafx.beans.InvalidationListener;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SkinBase;
import javafx.scene.effect.Reflection;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.scene.text.TextAlignment;
import javafx.scene.transform.Translate;
import javafx.util.Duration;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.materialdesign.MaterialDesign;

import java.awt.Desktop;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Skin implementation for {@link HelpPane}.
 */
public class HelpPaneSkin extends SkinBase<HelpPane> {

    private static final Logger LOGGER = Logger.getLogger(HelpPaneSkin.class.getName());

    private final ImageView imageView;
    private final Map<MarkerView, Line> markerLineMap = new HashMap<>();
    private final Map<MarkerView, VBox> markerTextBoxMap = new HashMap<>();
    private final Map<MarkerView, ScrollPane> markerTextPaneMap = new HashMap<>();
    private final InvalidationListener contextListener = it -> updateView();

    private Timeline imageTimeline;
    private Animation activeAnimation;
    private double scale;
    private double imageLocationX;
    private double imageLocationY;
    private double imageWidth;
    private double imageHeight;

    /**
     * Constructs a skin for the given help pane.
     *
     * @param control the help pane
     */
    public HelpPaneSkin(HelpPane control) {
        super(control);

        imageView = new ImageView();
        imageView.setManaged(false);
        StackPane.setAlignment(imageView, Pos.CENTER_LEFT);

        Reflection reflection = new Reflection();
        reflection.setFraction(.45);
        reflection.setTopOffset(20);
        reflection.setTopOpacity(.25);
        imageView.setEffect(reflection);

        StackPane background = new StackPane();
        background.getStyleClass().add("background");
        background.setOnMouseClicked(evt -> control.setContext(null));
        getChildren().addAll(background, imageView);

        control.contextProperty().addListener(contextListener);
        updateView();
    }

    @Override
    public void dispose() {
        stopActiveAnimation();
        getSkinnable().contextProperty().removeListener(contextListener);
        super.dispose();
    }

    private void updateView() {
        HelpContext context = getSkinnable().getContext();
        if (context != null && context.getHelpTargetNode() != null) {
            showContext(context);
        } else {
            stopActiveAnimation();
        }

        getSkinnable().requestLayout();
    }

    private void showContext(HelpContext context) {
        stopActiveAnimation();
        getChildren().removeIf(node -> !(node instanceof StackPane) && !(node instanceof ImageView));
        markerLineMap.clear();
        markerTextBoxMap.clear();
        markerTextPaneMap.clear();

        Node helpTargetNode = context.getHelpTargetNode();
        Bounds layoutBounds = helpTargetNode.getLayoutBounds();
        int snapshotWidth = (int) layoutBounds.getWidth();
        int snapshotHeight = (int) layoutBounds.getHeight();

        if (context.isWrapped()) {
            snapshotWidth += 60;
            snapshotHeight += 60;
        }

        WritableImage writableImage = new WritableImage(snapshotWidth, snapshotHeight);
        SnapshotParameters parameters = new SnapshotParameters();
        if (context.isWrapped()) {
            parameters.setTransform(new Translate(20, 20));
            parameters.setFill(context.getWrapPaint());
        } else {
            parameters.setFill(Color.TRANSPARENT);
        }

        Image snapshot = helpTargetNode.snapshot(parameters, writableImage);
        imageView.setImage(snapshot);
        imageView.setFitWidth(snapshot.getWidth());
        imageView.setFitHeight(snapshot.getHeight());

        double localX = helpTargetNode.localToScene(helpTargetNode.getLayoutBounds()).getMinX()
                - getSkinnable().localToScene(getSkinnable().getLayoutBounds()).getMinX();
        double localY = helpTargetNode.localToScene(helpTargetNode.getLayoutBounds()).getMinY()
                - getSkinnable().localToScene(getSkinnable().getLayoutBounds()).getMinY();
        imageView.setLayoutX(localX);
        imageView.setLayoutY(localY);

        calculateImageBounds();

        KeyValue layoutXValue = new KeyValue(imageView.layoutXProperty(), imageLocationX);
        KeyValue layoutYValue = new KeyValue(imageView.layoutYProperty(), imageLocationY);
        KeyValue widthValue = new KeyValue(imageView.fitWidthProperty(), imageWidth);
        KeyValue heightValue = new KeyValue(imageView.fitHeightProperty(), imageHeight);
        KeyFrame keyFrame = new KeyFrame(Duration.millis(250), layoutXValue, layoutYValue, widthValue, heightValue);

        imageTimeline = new Timeline(keyFrame);
        activeAnimation = imageTimeline;
        imageTimeline.setOnFinished(evt -> {
            if (getSkinnable().getContext() != context) {
                return;
            }

            ParallelTransition parallelTransition = new ParallelTransition();
            context.getHelpMarkers().forEach(marker ->
                    parallelTransition.getChildren().add(createMarker(helpTargetNode, marker)));
            getSkinnable().requestLayout();
            activeAnimation = parallelTransition;
            parallelTransition.setOnFinished(event -> {
                if (getSkinnable().getContext() == context) {
                    animateLines(context);
                }
            });
            parallelTransition.play();
        });
        imageTimeline.play();
    }

    Animation createMarker(Node targetNode, HelpMarker marker) {
        Set<Node> nodes = targetNode.lookupAll(marker.getSelector());
        Timeline markerTimeline = new Timeline();

        if (nodes != null) {
            Bounds targetBounds = targetNode.localToScene(targetNode.getLayoutBounds());
            nodes.forEach(node -> {
                MarkerView markerView = new MarkerView(marker, targetBounds,
                        node.localToScene(node.getLayoutBounds()), getSkinnable().getContext().isWrapped());
                Line markerLine = new Line();

                Label titleLabel = new Label(marker.getTitle());
                titleLabel.getStyleClass().add("title");
                titleLabel.setWrapText(true);
                titleLabel.setMinHeight(Region.USE_PREF_SIZE);

                Label descriptionLabel = new Label(marker.getDescription());
                descriptionLabel.setMaxWidth(200);
                descriptionLabel.setWrapText(true);
                descriptionLabel.setMinHeight(Region.USE_PREF_SIZE);
                descriptionLabel.getStyleClass().add("description");

                VBox textBox = new VBox();
                textBox.getStyleClass().add("text-box");
                if (marker.getLineDirection() == Direction.DOWN) {
                    textBox.getChildren().setAll(descriptionLabel, titleLabel);
                } else {
                    textBox.getChildren().setAll(titleLabel, descriptionLabel);
                }

                if (marker.getUrl() != null) {
                    try {
                        URL url = new URL(marker.getUrl());
                        FontIcon linkIcon = new FontIcon(MaterialDesign.MDI_OPEN_IN_NEW);
                        Label linkLabel = new Label();
                        linkLabel.setGraphic(linkIcon);
                        linkLabel.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
                        linkLabel.getStyleClass().add("link-icon");
                        linkLabel.setCursor(Cursor.HAND);
                        linkLabel.setOnMouseClicked(evt -> {
                            if (Desktop.isDesktopSupported()) {
                                try {
                                    Desktop.getDesktop().browse(url.toURI());
                                } catch (Exception ex) {
                                    LOGGER.log(Level.WARNING, "Unable to open help marker URL", ex);
                                }
                            }
                        });
                        textBox.getChildren().add(linkLabel);
                    } catch (MalformedURLException ex) {
                        LOGGER.log(Level.WARNING, "Unable to parse help marker URL", ex);
                    }
                }

                markerLine.getStyleClass().add("marker-line");
                markerLine.setManaged(false);
                ScrollPane textPane = new ScrollPane(textBox);
                textPane.getStyleClass().add("text-scroll-pane");
                textPane.setManaged(false);
                textPane.setFitToWidth(true);
                textPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
                textPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
                markerLineMap.put(markerView, markerLine);
                markerTextBoxMap.put(markerView, textBox);
                markerTextPaneMap.put(markerView, textPane);
                getChildren().addAll(markerView, markerLine, textPane);

                markerView.applyCss();
                markerLine.applyCss();
                textPane.applyCss();
                markerView.toFront();

                markerView.setOpacity(0);
                markerLine.setOpacity(0);
                textPane.setOpacity(0);

                KeyValue keyValueX = null;
                KeyValue keyValueY = null;
                final int outOfSightValue = 100;
                Point2D point = calculateMarkerLocation(markerView)
                        .subtract(markerView.prefWidth(-1) / 2, markerView.prefHeight(-1) / 2);

                markerView.setLayoutX(point.getX());
                markerView.setLayoutY(point.getY());
                markerView.resize(markerView.prefWidth(-1), markerView.prefHeight(-1));

                switch (marker.getHandleLocation().getVpos()) {
                    case TOP:
                        markerView.setLayoutY(-outOfSightValue);
                        keyValueY = new KeyValue(markerView.layoutYProperty(), point.getY());
                        break;
                    case BOTTOM:
                        markerView.setLayoutY(getSkinnable().getHeight() + outOfSightValue);
                        keyValueY = new KeyValue(markerView.layoutYProperty(), point.getY());
                        break;
                    default:
                        break;
                }

                switch (marker.getHandleLocation().getHpos()) {
                    case LEFT:
                        markerView.setLayoutX(-outOfSightValue);
                        keyValueX = new KeyValue(markerView.layoutXProperty(), point.getX());
                        break;
                    case RIGHT:
                        markerView.setLayoutX(getSkinnable().getWidth() + outOfSightValue);
                        keyValueX = new KeyValue(markerView.layoutXProperty(), point.getX());
                        break;
                    default:
                        break;
                }

                List<KeyValue> values = new ArrayList<>();
                if (keyValueX != null) {
                    values.add(keyValueX);
                }
                if (keyValueY != null) {
                    values.add(keyValueY);
                }

                KeyFrame moveMarker = new KeyFrame(Duration.millis(250), values.toArray(new KeyValue[0]));
                KeyFrame showMarker = new KeyFrame(Duration.millis(250), new KeyValue(markerView.opacityProperty(), 1));
                markerTimeline.getKeyFrames().addAll(moveMarker, showMarker);
            });
        }

        return markerTimeline;
    }

    private void animateLines(HelpContext context) {
        SequentialTransition sequentialTransition = new SequentialTransition();

        for (MarkerView markerView : markerLineMap.keySet()) {
            HelpMarker marker = markerView.getMarker();
            Line line = markerLineMap.get(markerView);
            FadeTransition fadeLine = new FadeTransition(Duration.millis(150), line);
            fadeLine.setToValue(1);

            Point2D lineEnd = calculateLineEnd(markerView);
            KeyFrame keyFrame;

            switch (marker.getLineDirection()) {
                case UP:
                case DOWN:
                    KeyValue lineEndY = new KeyValue(line.endYProperty(), lineEnd.getY());
                    line.setEndX(lineEnd.getX());
                    line.setEndY(line.getStartY());
                    keyFrame = new KeyFrame(Duration.millis(150), lineEndY);
                    break;
                case LEFT:
                case RIGHT:
                default:
                    KeyValue lineEndX = new KeyValue(line.endXProperty(), lineEnd.getX());
                    line.setEndX(line.getStartX());
                    line.setEndY(lineEnd.getY());
                    keyFrame = new KeyFrame(Duration.millis(150), lineEndX);
                    break;
            }

            Timeline lineTimeline = new Timeline(keyFrame);
            sequentialTransition.getChildren().add(new ParallelTransition(fadeLine, lineTimeline));

            ScrollPane textPane = markerTextPaneMap.get(markerView);
            FadeTransition fadeText = new FadeTransition(Duration.millis(150), textPane);
            fadeText.setToValue(1);
            sequentialTransition.getChildren().add(fadeText);
        }

        activeAnimation = sequentialTransition;
        sequentialTransition.play();
    }

    private void stopActiveAnimation() {
        if (activeAnimation != null) {
            activeAnimation.stop();
            activeAnimation = null;
        }
    }

    Animation getActiveAnimation() {
        return activeAnimation;
    }

    private Point2D calculateMarkerLocation(MarkerView view) {
        return new Point2D(view.getRelativeX(scale) + imageLocationX, view.getRelativeY(scale) + imageLocationY);
    }

    private Point2D calculateLineEnd(MarkerView view) {
        Point2D point = calculateMarkerLocation(view);
        double x = point.getX();
        double y = point.getY();
        double pixelOffset = getSkinnable().getOffsetInPixels() * view.getMarker().getOffset();

        switch (view.getMarker().getLineDirection()) {
            case UP:
                return new Point2D(x, imageLocationY - pixelOffset);
            case RIGHT:
                return new Point2D(imageLocationX + imageWidth + pixelOffset, y);
            case LEFT:
                return new Point2D(imageLocationX - pixelOffset, y);
            case DOWN:
                return new Point2D(x, imageLocationY + imageHeight + pixelOffset);
            default:
                throw new IllegalArgumentException("Unknown line direction: " + view.getMarker().getLineDirection());
        }
    }

    @Override
    protected void layoutChildren(double contentX, double contentY, double contentWidth, double contentHeight) {
        if (imageTimeline != null && imageTimeline.getStatus() == Animation.Status.RUNNING) {
            return;
        }

        super.layoutChildren(contentX, contentY, contentWidth, contentHeight);
        if (imageView.getImage() == null) {
            return;
        }

        calculateImageBounds();
        imageView.setFitWidth(imageWidth);
        imageView.setFitHeight(imageHeight);
        imageView.resizeRelocate(imageLocationX, imageLocationY, imageWidth, imageHeight);

        for (Node node : getChildren()) {
            if (node instanceof MarkerView) {
                layoutMarker((MarkerView) node);
            }
        }
    }

    void layoutMarker(MarkerView view) {
        double preferredWidth = view.prefWidth(-1);
        double preferredHeight = view.prefHeight(-1);
        Point2D point = calculateMarkerLocation(view);
        double x = point.getX();
        double y = point.getY();
        view.resizeRelocate(x - preferredWidth / 2, y - preferredHeight / 2, preferredWidth, preferredHeight);

        HelpMarker marker = view.getMarker();
        Line line = markerLineMap.get(view);
        line.setStartX(x);
        line.setStartY(y);
        Point2D lineEnd = calculateLineEnd(view);
        line.setEndX(lineEnd.getX());
        line.setEndY(lineEnd.getY());

        final int offsetConstant = 60;
        VBox textBox = markerTextBoxMap.get(view);
        ScrollPane textPane = markerTextPaneMap.get(view);
        double halfStroke = line.getStrokeWidth() / 2;
        double textBoxWidth = Math.min(textBox.prefWidth(-1), getSkinnable().getWidth());
        double textBoxHeight = Math.min(textBox.prefHeight(textBoxWidth), getSkinnable().getHeight());
        double textX;
        double textY;

        switch (marker.getLineDirection()) {
            case UP:
                if (marker.getTextLocation() == Side.RIGHT) {
                    textX = x;
                } else {
                    textBox.setAlignment(Pos.TOP_RIGHT);
                    textX = x - textBoxWidth;
                    alignText(textBox);
                }
                textY = line.getEndY() - halfStroke;
                break;
            case RIGHT:
                textX = line.getEndX() - offsetConstant / 2d;
                textY = y - halfStroke;
                break;
            case LEFT:
                textBox.setAlignment(Pos.TOP_RIGHT);
                textX = line.getEndX() - textBoxWidth + offsetConstant / 2d;
                textY = y - halfStroke;
                alignText(textBox);
                break;
            case DOWN:
                if (marker.getTextLocation() == Side.RIGHT) {
                    textX = x;
                } else {
                    textBox.setAlignment(Pos.TOP_RIGHT);
                    textX = x - textBoxWidth;
                    alignText(textBox);
                }
                textY = line.getEndY() - textBoxHeight + halfStroke;
                break;
            default:
                throw new IllegalArgumentException("Unknown line direction: " + marker.getLineDirection());
        }
        textX = Math.max(0, Math.min(textX, getSkinnable().getWidth() - textBoxWidth));
        textY = Math.max(0, Math.min(textY, getSkinnable().getHeight() - textBoxHeight));
        textPane.resizeRelocate(textX, textY, textBoxWidth, textBoxHeight);
    }

    private void calculateImageBounds() {
        Insets insets = getSkinnable().getInsets();
        double contentWidth = getSkinnable().getWidth() - insets.getLeft() - insets.getRight();
        double contentHeight = getSkinnable().getHeight() - insets.getTop() - insets.getBottom();
        double scaleX = (contentWidth * .65) / imageView.getImage().getWidth();
        double scaleY = (contentHeight * .65) / imageView.getImage().getHeight();

        scale = Math.min(scaleX, scaleY);
        imageWidth = imageView.getImage().getWidth() * scale;
        imageHeight = imageView.getImage().getHeight() * scale;
        imageLocationX = insets.getLeft() + (contentWidth - imageWidth) / 2;
        imageLocationY = insets.getTop() + (contentHeight - imageHeight) / 2;
    }

    private void alignText(VBox textBox) {
        textBox.getChildren().stream()
                .filter(node -> node instanceof Label)
                .map(node -> (Label) node)
                .forEach(label -> label.setTextAlignment(TextAlignment.RIGHT));
    }

    static class MarkerView extends Region {

        private final HelpMarker marker;
        private final Bounds targetBounds;
        private final Bounds nodeBounds;
        private final boolean wrapped;

        MarkerView(HelpMarker marker, Bounds targetBounds, Bounds nodeBounds, boolean wrapped) {
            this.marker = marker;
            this.targetBounds = targetBounds;
            this.nodeBounds = nodeBounds;
            this.wrapped = wrapped;
            getStyleClass().add("marker-view");
        }

        HelpMarker getMarker() {
            return marker;
        }

        double getRelativeX(double scale) {
            double x = (nodeBounds.getMinX() - targetBounds.getMinX() + (wrapped ? 20 : 0)) * scale;
            switch (marker.getHandleLocation().getHpos()) {
                case CENTER:
                    return x + nodeBounds.getWidth() / 2 * scale;
                case RIGHT:
                    return x + nodeBounds.getWidth() * scale;
                default:
                    return x;
            }
        }

        double getRelativeY(double scale) {
            double y = (nodeBounds.getMinY() - targetBounds.getMinY() + (wrapped ? 20 : 0)) * scale;
            switch (marker.getHandleLocation().getVpos()) {
                case CENTER:
                    return y + nodeBounds.getHeight() / 2 * scale;
                case BOTTOM:
                    return y + nodeBounds.getHeight() * scale;
                default:
                    return y;
            }
        }
    }
}
