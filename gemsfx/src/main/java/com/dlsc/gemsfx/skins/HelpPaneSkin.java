package com.dlsc.gemsfx.skins;

import com.dlsc.gemsfx.help.HelpPane;
import com.dlsc.gemsfx.help.HelpPane.HelpMarker;
import com.dlsc.gemsfx.help.HelpPane.HelpMarker.Direction;
import com.dlsc.gemsfx.util.ResourceBundleManager.BundleType;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.Timeline;
import javafx.beans.InvalidationListener;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.ObjectBinding;
import javafx.css.PseudoClass;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SkinBase;
import javafx.scene.control.Tooltip;
import javafx.scene.effect.Reflection;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Region;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
import javafx.scene.shape.Shape;
import javafx.scene.text.TextAlignment;
import javafx.scene.transform.Translate;
import javafx.util.Duration;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.materialdesign.MaterialDesign;

import java.awt.Desktop;
import java.net.MalformedURLException;
import java.net.URL;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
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
    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");
    private static final int MAX_PAGE_DOTS = 7;
    private static final double PAGE_DOT_WIDTH = 24;
    private static final double PAGE_BOTTOM_GAP = 10;

    private final ImageView imageView;
    private final StackPane background;
    private final HBox pageControls;
    private final Button previousPage;
    private final Button nextPage;
    private final HBox pageDots;
    private final String pageText;
    private final String currentPageText;
    private int dotWindowStart = -1;
    private int dotWindowSize = -1;
    private int dotsPageCount = -1;
    private final Map<MarkerView, Shape> markerLineMap = new LinkedHashMap<>();
    private final Map<MarkerView, VBox> markerTextBoxMap = new LinkedHashMap<>();
    private final Map<MarkerView, ScrollPane> markerTextPaneMap = new LinkedHashMap<>();
    private final InvalidationListener contextListener = it -> updateView();
    private final InvalidationListener layoutModeListener = it -> updateView();

    private Timeline imageTimeline;
    private Animation activeAnimation;
    private int currentPage;
    private int pageCount;
    private boolean automaticLayoutInitialized;
    private final Set<MarkerView> displayedMarkers = new HashSet<>();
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

        background = new StackPane();
        background.getStyleClass().add("background");
        background.setOnMouseClicked(evt -> control.hideHelp());
        previousPage = new Button();
        previousPage.getStyleClass().addAll("help-page-arrow", "help-previous-page");
        previousPage.setGraphic(new FontIcon(MaterialDesign.MDI_CHEVRON_LEFT));
        String previousText = BundleType.HELP_PANE.getString("accessible.text.previous-page", "Previous page");
        previousPage.setAccessibleText(previousText);
        previousPage.setTooltip(new Tooltip(previousText));
        nextPage = new Button();
        nextPage.getStyleClass().addAll("help-page-arrow", "help-next-page");
        nextPage.setGraphic(new FontIcon(MaterialDesign.MDI_CHEVRON_RIGHT));
        String nextText = BundleType.HELP_PANE.getString("accessible.text.next-page", "Next page");
        nextPage.setAccessibleText(nextText);
        nextPage.setTooltip(new Tooltip(nextText));
        pageText = BundleType.HELP_PANE.getString("accessible.text.page", "Page {0} of {1}");
        currentPageText = BundleType.HELP_PANE.getString("accessible.text.current-page", "Current page, {0} of {1}");
        pageDots = new HBox(2);
        pageDots.getStyleClass().add("help-page-dots");
        pageDots.setAlignment(Pos.CENTER);
        pageControls = new HBox(6, previousPage, pageDots, nextPage);
        pageControls.getStyleClass().add("help-page-controls");
        pageControls.setAlignment(Pos.CENTER);
        pageControls.setManaged(false);
        pageControls.setVisible(false);
        previousPage.setOnAction(evt -> changePage(currentPage - 1));
        nextPage.setOnAction(evt -> changePage(currentPage + 1));
        getChildren().addAll(background, imageView, pageControls);

        control.helpTargetProperty().addListener(contextListener);
        control.automaticLayoutProperty().addListener(layoutModeListener);
        updateView();
    }

    @Override
    public void dispose() {
        stopActiveAnimation();
        getSkinnable().helpTargetProperty().removeListener(contextListener);
        getSkinnable().automaticLayoutProperty().removeListener(layoutModeListener);
        super.dispose();
    }

    private void updateView() {
        Node target = getSkinnable().getHelpTarget();
        if (target != null) {
            showTarget(target);
        } else {
            stopActiveAnimation();
        }

        getSkinnable().requestLayout();
    }

    private void showTarget(Node helpTargetNode) {
        stopActiveAnimation();
        getChildren().removeIf(node -> node != background && node != imageView && node != pageControls);
        markerLineMap.clear();
        markerTextBoxMap.clear();
        markerTextPaneMap.clear();
        currentPage = 0;
        pageCount = 0;
        automaticLayoutInitialized = false;
        displayedMarkers.clear();
        pageControls.setVisible(false);

        Bounds layoutBounds = helpTargetNode.getLayoutBounds();
        int snapshotWidth = (int) layoutBounds.getWidth();
        int snapshotHeight = (int) layoutBounds.getHeight();
        boolean wrapped = getSkinnable().isWrapped();

        if (wrapped) {
            snapshotWidth += 60;
            snapshotHeight += 60;
        }

        WritableImage writableImage = new WritableImage(snapshotWidth, snapshotHeight);
        SnapshotParameters parameters = new SnapshotParameters();
        if (wrapped) {
            parameters.setTransform(new Translate(20, 20));
            parameters.setFill(getSkinnable().getWrapPaint());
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

        Timeline timeline = new Timeline(keyFrame);
        imageTimeline = timeline;
        activeAnimation = timeline;
        timeline.setOnFinished(evt -> {
            if (imageTimeline != timeline || getSkinnable().getHelpTarget() != helpTargetNode) {
                return;
            }

            ParallelTransition parallelTransition = new ParallelTransition();
            addMarkers(helpTargetNode, helpTargetNode, wrapped, parallelTransition);
            getSkinnable().requestLayout();
            activeAnimation = parallelTransition;
            parallelTransition.setOnFinished(event -> {
                if (activeAnimation == parallelTransition && getSkinnable().getHelpTarget() == helpTargetNode) {
                    animateLines();
                }
            });
            parallelTransition.play();
        });
        timeline.play();
    }

    private void addMarkers(Node target, Node node, boolean wrapped, ParallelTransition transition) {
        if (node.hasProperties()) {
            Object value = node.getProperties().get(HelpPane.HELP_CONTEXT_KEY);
            if (value instanceof HelpMarker) {
                transition.getChildren().add(createMarker(target, node, (HelpMarker) value, wrapped));
            }
        }
        if (node instanceof Parent) {
            for (Node child : ((Parent) node).getChildrenUnmodifiable()) {
                addMarkers(target, child, wrapped, transition);
            }
        }
    }

    Animation createMarker(Node targetNode, Node node, HelpMarker marker, boolean wrapped) {
        Timeline markerTimeline = new Timeline();

        Bounds targetBounds = targetNode.localToScene(targetNode.getLayoutBounds());
        MarkerView markerView = new MarkerView(marker, targetBounds,
                node.localToScene(node.getLayoutBounds()), wrapped);
        Shape markerLine = getSkinnable().isAutomaticLayout() ? new Path() : new Line();
        if (markerLine instanceof Path) {
            ((Path) markerLine).setFill(null);
        }

        Label titleLabel = new Label();
        titleLabel.textProperty().bind(marker.titleProperty());
        titleLabel.getStyleClass().add("title");
        titleLabel.setWrapText(true);
        titleLabel.setMinHeight(Region.USE_PREF_SIZE);

        Label descriptionLabel = new Label();
        descriptionLabel.textProperty().bind(marker.descriptionProperty());
        descriptionLabel.setMaxWidth(200);
        descriptionLabel.setWrapText(true);
        descriptionLabel.setMinHeight(Region.USE_PREF_SIZE);
        descriptionLabel.getStyleClass().add("description");

        VBox textBox = new VBox();
        textBox.getStyleClass().add("text-box");
        if (!getSkinnable().isAutomaticLayout() && marker.getLineDirection() == Direction.DOWN) {
            textBox.getChildren().setAll(descriptionLabel, titleLabel);
        } else {
            textBox.getChildren().setAll(titleLabel, descriptionLabel);
        }

        ObjectBinding<URL> url = Bindings.createObjectBinding(() -> {
            if (marker.getUrl() == null) {
                return null;
            }
            try {
                return new URL(marker.getUrl());
            } catch (MalformedURLException ex) {
                LOGGER.log(Level.WARNING, "Unable to parse help marker URL", ex);
                return null;
            }
        }, marker.urlProperty());
        Label linkLabel = new Label();
        linkLabel.setGraphic(new FontIcon(MaterialDesign.MDI_OPEN_IN_NEW));
        linkLabel.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        linkLabel.getStyleClass().add("link-icon");
        linkLabel.setCursor(Cursor.HAND);
        linkLabel.visibleProperty().bind(url.isNotNull());
        linkLabel.managedProperty().bind(linkLabel.visibleProperty());
        linkLabel.setOnMouseClicked(evt -> {
            URL currentUrl = url.get();
            if (currentUrl != null && Desktop.isDesktopSupported()) {
                try {
                    Desktop.getDesktop().browse(currentUrl.toURI());
                } catch (Exception ex) {
                    LOGGER.log(Level.WARNING, "Unable to open help marker URL", ex);
                }
            }
        });
        textBox.getChildren().add(linkLabel);

        HelpPane control = getSkinnable();
        titleLabel.textProperty().addListener(it -> control.requestLayout());
        descriptionLabel.textProperty().addListener(it -> control.requestLayout());
        linkLabel.visibleProperty().addListener(it -> control.requestLayout());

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

        Pos animationPosition = getSkinnable().isAutomaticLayout() ? Pos.CENTER : marker.getHandleLocation();
        switch (animationPosition.getVpos()) {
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

        switch (animationPosition.getHpos()) {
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
        return markerTimeline;
    }

    private void animateLines() {
        SequentialTransition sequentialTransition = new SequentialTransition();

        if (getSkinnable().isAutomaticLayout()) {
            layoutAutomaticMarkers();
        }
        for (MarkerView markerView : markerLineMap.keySet()) {
            if (!markerView.isVisible()) {
                continue;
            }
            HelpMarker marker = markerView.getMarker();
            Shape line = markerLineMap.get(markerView);
            FadeTransition fadeLine = new FadeTransition(Duration.millis(150), line);
            fadeLine.setToValue(1);
            KeyFrame keyFrame;

            if (line instanceof Path) {
                Path path = (Path) line;
                double length = Math.max(1, pathLength(path));
                path.getStrokeDashArray().setAll(length, length);
                path.setStrokeDashOffset(length);
                keyFrame = new KeyFrame(Duration.millis(150),
                        new KeyValue(path.strokeDashOffsetProperty(), 0));
            } else {
                Line manualLine = (Line) line;
                Point2D lineEnd = calculateLineEnd(markerView);
                switch (marker.getLineDirection()) {
                    case UP:
                    case DOWN:
                        KeyValue lineEndY = new KeyValue(manualLine.endYProperty(), lineEnd.getY());
                        manualLine.setEndX(lineEnd.getX());
                        manualLine.setEndY(manualLine.getStartY());
                        keyFrame = new KeyFrame(Duration.millis(150), lineEndY);
                        break;
                    case LEFT:
                    case RIGHT:
                    default:
                        KeyValue lineEndX = new KeyValue(manualLine.endXProperty(), lineEnd.getX());
                        manualLine.setEndX(manualLine.getStartX());
                        manualLine.setEndY(lineEnd.getY());
                        keyFrame = new KeyFrame(Duration.millis(150), lineEndX);
                        break;
                }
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
        boolean automatic = getSkinnable().isAutomaticLayout();
        return new Point2D(view.getRelativeX(scale, automatic) + imageLocationX,
                view.getRelativeY(scale, automatic) + imageLocationY);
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

        if (getSkinnable().isAutomaticLayout()) {
            layoutAutomaticMarkers();
        } else {
            pageControls.setVisible(false);
            for (Node node : getChildren()) {
                if (node instanceof MarkerView) {
                    layoutMarker((MarkerView) node);
                }
            }
        }
    }

    private void changePage(int page) {
        if (page < 0 || page >= pageCount || page == currentPage) {
            return;
        }
        stopActiveAnimation();
        currentPage = page;
        revealMarkers();
        getSkinnable().requestLayout();
    }

    private void revealMarkers() {
        markerLineMap.forEach((view, line) -> {
            view.setOpacity(1);
            line.setOpacity(1);
            if (line instanceof Path) {
                line.getStrokeDashArray().clear();
                line.setStrokeDashOffset(0);
            }
            markerTextPaneMap.get(view).setOpacity(1);
        });
    }

    private void layoutAutomaticMarkers() {
        double width = getSkinnable().getWidth();
        double height = getSkinnable().getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        double layoutHeight = Math.max(1, height - 45 - PAGE_BOTTOM_GAP);
        List<HelpMarkerLayout.Item> items = new ArrayList<>();
        for (MarkerView view : markerLineMap.keySet()) {
            VBox textBox = markerTextBoxMap.get(view);
            double textWidth = Math.max(1, Math.min(textBox.prefWidth(-1), width * .4));
            double textHeight = Math.max(1, Math.min(textBox.prefHeight(textWidth), layoutHeight * .4));
            Label title = (Label) textBox.getChildren().get(0);
            double contentWidth = textWidth;
            if (textBox.prefHeight(textWidth) > textHeight) {
                ScrollPane textPane = markerTextPaneMap.get(view);
                ScrollBar verticalBar = (ScrollBar) textPane.lookup(".scroll-bar:vertical");
                if (verticalBar != null) {
                    contentWidth = Math.max(1, textWidth - verticalBar.prefWidth(-1));
                }
            }
            double titleWidth = Math.min(contentWidth, snapSizeX(title.prefWidth(-1)));
            double titleHeight = Math.min(textHeight, snapSizeY(title.prefHeight(titleWidth)));
            items.add(new HelpMarkerLayout.Item(view, calculateMarkerLocation(view), textWidth, textHeight,
                    titleWidth, titleHeight, markerLineMap.get(view).getStrokeWidth() / 2));
        }
        List<List<HelpMarkerLayout.Placement>> pages = HelpMarkerLayout.layout(items, width, layoutHeight,
                new BoundingBox(imageLocationX, imageLocationY, imageWidth, imageHeight));
        pageCount = pages.size();
        currentPage = Math.max(0, Math.min(currentPage, pageCount - 1));
        boolean multiplePages = pageCount > 1;
        pageControls.setVisible(multiplePages);
        previousPage.setDisable(currentPage == 0);
        nextPage.setDisable(currentPage >= pageCount - 1);
        if (multiplePages) {
            pageControls.applyCss();
            updatePageDots(width);
            pageControls.applyCss();
            double controlsWidth = Math.min(width, pageControls.prefWidth(-1));
            double controlsHeight = Math.min(Math.max(0, height - PAGE_BOTTOM_GAP),
                    Math.min(45, pageControls.prefHeight(controlsWidth)));
            pageControls.resizeRelocate((width - controlsWidth) / 2, Math.max(0, height - controlsHeight - PAGE_BOTTOM_GAP),
                    controlsWidth, controlsHeight);
            pageControls.toFront();
        }
        Set<MarkerView> visibleMarkers = new HashSet<>();
        if (pageCount > 0) {
            for (HelpMarkerLayout.Placement placement : pages.get(currentPage)) {
                visibleMarkers.add(placement.item.view);
            }
        }
        if (automaticLayoutInitialized && !displayedMarkers.equals(visibleMarkers)) {
            stopActiveAnimation();
            revealMarkers();
        }
        automaticLayoutInitialized = true;
        displayedMarkers.clear();
        displayedMarkers.addAll(visibleMarkers);
        for (MarkerView view : markerLineMap.keySet()) {
            boolean visible = visibleMarkers.contains(view);
            view.setVisible(visible);
            markerLineMap.get(view).setVisible(visible);
            markerTextPaneMap.get(view).setVisible(visible);
        }
        if (pageCount == 0) {
            return;
        }
        for (HelpMarkerLayout.Placement placement : pages.get(currentPage)) {
            MarkerView view = placement.item.view;
            Point2D anchor = placement.item.anchor;
            double markerWidth = view.prefWidth(-1);
            double markerHeight = view.prefHeight(-1);
            view.resizeRelocate(anchor.getX() - markerWidth / 2, anchor.getY() - markerHeight / 2,
                    markerWidth, markerHeight);
            Path path = (Path) markerLineMap.get(view);
            setRoute(path, placement.route);
            ScrollPane textPane = markerTextPaneMap.get(view);
            Bounds bounds = placement.bounds;
            textPane.resizeRelocate(bounds.getMinX(), bounds.getMinY(), bounds.getWidth(), bounds.getHeight());
        }
    }

    private void updatePageDots(double width) {
        Insets insets = pageControls.getInsets();
        double remaining = width - insets.getLeft() - insets.getRight()
                - previousPage.prefWidth(-1) - nextPage.prefWidth(-1) - 2 * pageControls.getSpacing();
        int count = Math.min(pageCount, Math.min(MAX_PAGE_DOTS,
                Math.max(1, (int) ((remaining + pageDots.getSpacing()) / (PAGE_DOT_WIDTH + pageDots.getSpacing())))));
        int start = Math.max(0, Math.min(currentPage - count / 2, pageCount - count));
        if (start != dotWindowStart || count != dotWindowSize || pageCount != dotsPageCount) {
            boolean restoreFocus = pageDots.getChildren().stream().anyMatch(Node::isFocused);
            pageDots.getChildren().clear();
            for (int i = start; i < start + count; i++) {
                final int page = i;
                Button dot = new Button();
                dot.getStyleClass().add("help-page-dot");
                Region graphic = new Region();
                graphic.getStyleClass().add("dot");
                dot.setGraphic(graphic);
                dot.setOnAction(evt -> changePage(page));
                pageDots.getChildren().add(dot);
            }
            dotWindowStart = start;
            dotWindowSize = count;
            dotsPageCount = pageCount;
            if (restoreFocus) {
                pageDots.getChildren().get(currentPage - start).requestFocus();
            }
        }
        for (int i = 0; i < pageDots.getChildren().size(); i++) {
            Button dot = (Button) pageDots.getChildren().get(i);
            int page = start + i;
            boolean selected = page == currentPage;
            dot.pseudoClassStateChanged(SELECTED, selected);
            String text = MessageFormat.format(selected ? currentPageText : pageText, page + 1, pageCount);
            if (!text.equals(dot.getAccessibleText())) {
                dot.setAccessibleText(text);
                dot.setTooltip(new Tooltip(text));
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
        Line line = (Line) markerLineMap.get(view);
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

    private static void setRoute(Path path, List<Point2D> route) {
        if (path.getElements().size() == route.size()) {
            boolean unchanged = true;
            for (int i = 0; i < route.size(); i++) {
                PathElement element = path.getElements().get(i);
                Point2D point = route.get(i);
                if (i == 0 && element instanceof MoveTo) {
                    MoveTo move = (MoveTo) element;
                    unchanged &= move.getX() == point.getX() && move.getY() == point.getY();
                } else if (i > 0 && element instanceof LineTo) {
                    LineTo line = (LineTo) element;
                    unchanged &= line.getX() == point.getX() && line.getY() == point.getY();
                } else {
                    unchanged = false;
                }
            }
            if (unchanged) {
                return;
            }
        }
        double previousLength = pathLength(path);
        path.getElements().clear();
        Point2D start = route.get(0);
        path.getElements().add(new MoveTo(start.getX(), start.getY()));
        for (int i = 1; i < route.size(); i++) {
            Point2D point = route.get(i);
            path.getElements().add(new LineTo(point.getX(), point.getY()));
        }
        if (!path.getStrokeDashArray().isEmpty()) {
            double length = Math.max(1, pathLength(path));
            double progress = previousLength > 0 ? path.getStrokeDashOffset() / previousLength : 0;
            path.getStrokeDashArray().setAll(length, length);
            path.setStrokeDashOffset(progress * length);
        }
    }

    private static double pathLength(Path path) {
        double length = 0;
        double x = 0;
        double y = 0;
        for (PathElement element : path.getElements()) {
            if (element instanceof MoveTo) {
                x = ((MoveTo) element).getX();
                y = ((MoveTo) element).getY();
            } else if (element instanceof LineTo) {
                LineTo line = (LineTo) element;
                length += Math.hypot(line.getX() - x, line.getY() - y);
                x = line.getX();
                y = line.getY();
            }
        }
        return length;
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
            return getRelativeX(scale, false);
        }

        double getRelativeX(double scale, boolean automatic) {
            double x = (nodeBounds.getMinX() - targetBounds.getMinX() + (wrapped ? 20 : 0)) * scale;
            switch ((automatic ? Pos.CENTER : marker.getHandleLocation()).getHpos()) {
                case CENTER:
                    return x + nodeBounds.getWidth() / 2 * scale;
                case RIGHT:
                    return x + nodeBounds.getWidth() * scale;
                default:
                    return x;
            }
        }

        double getRelativeY(double scale) {
            return getRelativeY(scale, false);
        }

        double getRelativeY(double scale, boolean automatic) {
            double y = (nodeBounds.getMinY() - targetBounds.getMinY() + (wrapped ? 20 : 0)) * scale;
            switch ((automatic ? Pos.CENTER : marker.getHandleLocation()).getVpos()) {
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
