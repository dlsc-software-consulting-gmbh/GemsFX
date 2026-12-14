package com.dlsc.gemsfx.skins;

import com.dlsc.gemsfx.ContextHelpView;
import com.dlsc.gemsfx.ContextHelpView.HelpMarker;
import com.dlsc.gemsfx.util.ResourceBundleManager.BundleType;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.Timeline;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.ObjectBinding;
import javafx.css.PseudoClass;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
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
import javafx.scene.input.MouseButton;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderStroke;
import javafx.scene.layout.BorderStrokeStyle;
import javafx.scene.layout.BorderWidths;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.Region;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
import javafx.scene.shape.Rectangle;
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
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Skin implementation for {@link ContextHelpView}.
 */
public class ContextHelpViewSkin extends SkinBase<ContextHelpView> {

    private static final Logger LOGGER = Logger.getLogger(ContextHelpViewSkin.class.getName());
    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");
    private static final PseudoClass ALIGNED_DESCRIPTION = PseudoClass.getPseudoClass("aligned-description");
    private static final PseudoClass CLICKABLE = PseudoClass.getPseudoClass("clickable");
    private static final int MAX_PAGE_DOTS = 7;
    private static final double CONTENT_PADDING = 20;
    private static final double MIN_PAGE_AREA_HEIGHT = 45;

    private final ImageView imageView;
    private final StackPane snapshotPane;
    private Insets snapshotInsets = Insets.EMPTY;
    private boolean snapshotWrapped;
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
    private final Map<MarkerView, Path> markerLineMap = new LinkedHashMap<>();
    private final Map<MarkerView, VBox> markerTextBoxMap = new LinkedHashMap<>();
    private final Map<MarkerView, ScrollPane> markerTextPaneMap = new LinkedHashMap<>();
    private final InvalidationListener contextListener = it -> updateView();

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
     * Constructs a skin for the given context help view.
     *
     * @param control the context help view
     */
    public ContextHelpViewSkin(ContextHelpView control) {
        super(control);

        imageView = new ImageView();
        imageView.getStyleClass().add("snapshot-image");
        imageView.setManaged(false);
        snapshotPane = new StackPane(imageView);
        snapshotPane.getStyleClass().add("snapshot");
        snapshotPane.setManaged(false);
        clipToContent(snapshotPane);
        snapshotPane.prefWidthProperty().addListener(it -> resizeSnapshot());
        snapshotPane.prefHeightProperty().addListener(it -> resizeSnapshot());
        registerChangeListener(control.wrapBorderColorProperty(), it -> resizeSnapshot());
        registerChangeListener(control.wrapBackgroundColorProperty(), it -> resizeSnapshot());

        Reflection reflection = new Reflection();
        reflection.fractionProperty().bind(control.reflectionFractionProperty());
        reflection.topOffsetProperty().bind(control.reflectionTopOffsetProperty());
        reflection.topOpacityProperty().bind(control.reflectionTopOpacityProperty());
        reflection.bottomOpacityProperty().bind(control.reflectionBottomOpacityProperty());
        snapshotPane.setEffect(reflection);

        background = new StackPane();
        background.getStyleClass().add("background");
        background.setOnMouseClicked(evt -> {
            if (evt.isStillSincePress()) {
                control.hideHelp();
            }
        });
        previousPage = new Button();
        previousPage.getStyleClass().addAll("help-page-arrow", "help-previous-page");
        previousPage.setGraphic(new FontIcon(MaterialDesign.MDI_CHEVRON_LEFT));
        String previousText = BundleType.CONTEXT_HELP_VIEW.getString("accessible.text.previous-page", "Previous page");
        previousPage.setAccessibleText(previousText);
        previousPage.setTooltip(new Tooltip(previousText));
        nextPage = new Button();
        nextPage.getStyleClass().addAll("help-page-arrow", "help-next-page");
        nextPage.setGraphic(new FontIcon(MaterialDesign.MDI_CHEVRON_RIGHT));
        String nextText = BundleType.CONTEXT_HELP_VIEW.getString("accessible.text.next-page", "Next page");
        nextPage.setAccessibleText(nextText);
        nextPage.setTooltip(new Tooltip(nextText));
        pageText = BundleType.CONTEXT_HELP_VIEW.getString("accessible.text.page", "Page {0} of {1}");
        currentPageText = BundleType.CONTEXT_HELP_VIEW.getString("accessible.text.current-page", "Current page, {0} of {1}");
        pageDots = new HBox();
        pageDots.getStyleClass().add("help-page-dots");
        pageDots.setAlignment(Pos.CENTER);
        Button sampleDot = createPageDot(0);
        sampleDot.pseudoClassStateChanged(SELECTED, true);
        pageDots.getChildren().add(sampleDot);
        pageControls = new HBox(previousPage, pageDots, nextPage);
        pageControls.getStyleClass().add("help-page-controls");
        pageControls.setAlignment(Pos.CENTER);
        pageControls.setManaged(false);
        pageControls.setVisible(false);
        clipToContent(pageControls);
        observePageSize(previousPage);
        observePageSize(nextPage);
        observePageSize(pageDots);
        observePageSize(pageControls);
        pageDots.spacingProperty().addListener(it -> control.requestLayout());
        pageControls.spacingProperty().addListener(it -> control.requestLayout());
        previousPage.getGraphic().layoutBoundsProperty().addListener(it -> control.requestLayout());
        nextPage.getGraphic().layoutBoundsProperty().addListener(it -> control.requestLayout());
        previousPage.setOnAction(evt -> changePage(currentPage - 1));
        nextPage.setOnAction(evt -> changePage(currentPage + 1));
        getChildren().addAll(background, snapshotPane, pageControls);

        control.helpTargetProperty().addListener(contextListener);
        updateView();
    }

    @Override
    public void dispose() {
        stopActiveAnimation();
        getSkinnable().helpTargetProperty().removeListener(contextListener);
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
        getChildren().removeIf(node -> node != background && node != snapshotPane && node != pageControls);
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
        Insets insets = wrapped ? nonNegativeInsets(getSkinnable().getWrapInsets()) : Insets.EMPTY;

        WritableImage writableImage = new WritableImage(snapshotWidth, snapshotHeight);
        SnapshotParameters parameters = new SnapshotParameters();
        Bounds boundsInParent = helpTargetNode.localToParent(layoutBounds);
        parameters.setViewport(new Rectangle2D(boundsInParent.getMinX(), boundsInParent.getMinY(),
                snapshotWidth, snapshotHeight));
        parameters.setFill(Color.TRANSPARENT);

        Image snapshot = helpTargetNode.snapshot(parameters, writableImage);
        Bounds targetBounds = helpTargetNode.getLayoutBounds();
        List<MarkerTarget> markerTargets = collectMarkers(helpTargetNode);
        imageView.setImage(snapshot);
        snapshotInsets = insets;
        snapshotWrapped = wrapped;
        snapshotPane.setPrefSize(snapshot.getWidth() + insets.getLeft() + insets.getRight(),
                snapshot.getHeight() + insets.getTop() + insets.getBottom());
        resizeSnapshot();

        double localX = helpTargetNode.localToScene(helpTargetNode.getLayoutBounds()).getMinX()
                - getSkinnable().localToScene(getSkinnable().getLayoutBounds()).getMinX();
        double localY = helpTargetNode.localToScene(helpTargetNode.getLayoutBounds()).getMinY()
                - getSkinnable().localToScene(getSkinnable().getLayoutBounds()).getMinY();
        snapshotPane.setLayoutX(localX - insets.getLeft());
        snapshotPane.setLayoutY(localY - insets.getTop());

        calculateImageBounds();

        KeyValue layoutXValue = new KeyValue(snapshotPane.layoutXProperty(), imageLocationX);
        KeyValue layoutYValue = new KeyValue(snapshotPane.layoutYProperty(), imageLocationY);
        KeyValue widthValue = new KeyValue(snapshotPane.prefWidthProperty(), imageWidth);
        KeyValue heightValue = new KeyValue(snapshotPane.prefHeightProperty(), imageHeight);
        KeyFrame keyFrame = new KeyFrame(Duration.millis(250), layoutXValue, layoutYValue, widthValue, heightValue);

        Timeline timeline = new Timeline(keyFrame);
        imageTimeline = timeline;
        activeAnimation = timeline;
        timeline.setOnFinished(evt -> {
            if (imageTimeline != timeline || getSkinnable().getHelpTarget() != helpTargetNode) {
                return;
            }

            ParallelTransition parallelTransition = new ParallelTransition();
            for (MarkerTarget markerTarget : markerTargets) {
                parallelTransition.getChildren().add(createMarker(markerTarget.node, markerTarget.marker,
                        targetBounds, markerTarget.bounds, insets));
            }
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

    private List<MarkerTarget> collectMarkers(Node target) {
        List<MarkerTarget> markers = new ArrayList<>();
        Bounds clip = target.localToScene(target.getLayoutBounds());
        if (target.getScene() != null) {
            clip = intersect(clip, new BoundingBox(0, 0, target.getScene().getWidth(), target.getScene().getHeight()));
        }
        for (Node ancestor = target.getParent(); ancestor != null && clip != null; ancestor = ancestor.getParent()) {
            if (!ancestor.isVisible() || ancestor.getOpacity() <= 0) {
                return markers;
            }
            clip = intersectClip(clip, ancestor);
        }
        collectMarkers(target, target, clip, markers, getSkinnable().getTraversalPredicate());
        return markers;
    }

    private void collectMarkers(Node target, Node node, Bounds clip, List<MarkerTarget> markers,
                                Predicate<Node> predicate) {
        if (clip == null || !node.isVisible() || node.getOpacity() <= 0
                || (predicate != null && !predicate.test(node))) {
            return;
        }
        clip = intersectClip(clip, node);
        if (clip == null) {
            return;
        }
        if (node.hasProperties()) {
            Object value = node.getProperties().get(ContextHelpView.HELP_CONTEXT_KEY);
            if (value instanceof HelpMarker) {
                Bounds visible = intersect(clip, node.localToScene(node.getLayoutBounds()));
                if (visible != null) {
                    markers.add(new MarkerTarget(node, (HelpMarker) value, target.sceneToLocal(visible)));
                }
            }
        }
        if (node instanceof Parent) {
            for (Node child : ((Parent) node).getChildrenUnmodifiable()) {
                collectMarkers(target, child, clip, markers, predicate);
            }
        }
    }

    private static Bounds intersectClip(Bounds bounds, Node node) {
        Node clip = node.getClip();
        return clip == null ? bounds : intersect(bounds, node.localToScene(clip.localToParent(clip.getBoundsInLocal())));
    }

    private static Bounds intersect(Bounds first, Bounds second) {
        if (first == null || second == null) {
            return null;
        }
        double x = Math.max(first.getMinX(), second.getMinX());
        double y = Math.max(first.getMinY(), second.getMinY());
        double maxX = Math.min(first.getMaxX(), second.getMaxX());
        double maxY = Math.min(first.getMaxY(), second.getMaxY());
        return maxX > x && maxY > y ? new BoundingBox(x, y, maxX - x, maxY - y) : null;
    }

    private static final class MarkerTarget {
        private final Node node;
        private final HelpMarker marker;
        private final Bounds bounds;

        private MarkerTarget(Node node, HelpMarker marker, Bounds bounds) {
            this.node = node;
            this.marker = marker;
            this.bounds = bounds;
        }
    }

    Animation createMarker(Node targetNode, Node node, HelpMarker marker, Insets insets) {
        Bounds bounds = targetNode.sceneToLocal(node.localToScene(node.getLayoutBounds()));
        return createMarker(node, marker, targetNode.getLayoutBounds(), bounds, insets);
    }

    private Animation createMarker(Node node, HelpMarker marker, Bounds targetBounds, Bounds nodeBounds, Insets insets) {
        Timeline markerTimeline = new Timeline();
        MarkerView markerView = new MarkerView(marker, targetBounds,
                nodeBounds, insets);
        clipToContent(markerView);
        markerView.installInteraction(getSkinnable(), node);
        Path markerLine = new Path();
        markerLine.setFill(null);
        clipToContent(markerLine);

        Label titleLabel = new Label();
        titleLabel.textProperty().bind(marker.titleProperty());
        titleLabel.getStyleClass().add("title");
        titleLabel.setWrapText(true);
        titleLabel.setMinHeight(Region.USE_PREF_SIZE);

        Label descriptionLabel = new Label();
        descriptionLabel.textProperty().bind(marker.descriptionProperty());
        descriptionLabel.setWrapText(true);
        descriptionLabel.setMinHeight(Region.USE_PREF_SIZE);
        descriptionLabel.getStyleClass().add("description");

        VBox textBox = new VBox();
        textBox.getStyleClass().add("text-box");
        textBox.getChildren().setAll(titleLabel, descriptionLabel);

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

        ContextHelpView control = getSkinnable();
        markerLine.strokeWidthProperty().addListener(it -> control.requestLayout());
        titleLabel.textProperty().addListener(it -> control.requestLayout());
        titleLabel.fontProperty().addListener(it -> control.requestLayout());
        descriptionLabel.textProperty().addListener(it -> control.requestLayout());
        descriptionLabel.fontProperty().addListener(it -> control.requestLayout());
        linkLabel.visibleProperty().addListener(it -> control.requestLayout());

        markerLine.getStyleClass().add("marker-line");
        markerLine.setManaged(false);
        ScrollPane textPane = new ScrollPane(textBox);
        clipToContent(textPane);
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

        Point2D point = calculateMarkerLocation(markerView)
                .subtract(markerView.prefWidth(-1) / 2, markerView.prefHeight(-1) / 2);

        markerView.setLayoutX(point.getX());
        markerView.setLayoutY(point.getY());
        markerView.resize(markerView.prefWidth(-1), markerView.prefHeight(-1));

        KeyFrame showMarker = new KeyFrame(Duration.millis(250), new KeyValue(markerView.opacityProperty(), 1));
        markerTimeline.getKeyFrames().add(showMarker);
        return markerTimeline;
    }

    private void animateLines() {
        SequentialTransition sequentialTransition = new SequentialTransition();

        layoutAutomaticMarkers();
        for (MarkerView markerView : markerLineMap.keySet()) {
            if (!markerView.isVisible()) {
                continue;
            }
            Path path = markerLineMap.get(markerView);
            FadeTransition fadeLine = new FadeTransition(Duration.millis(150), path);
            fadeLine.setToValue(1);
            double length = Math.max(1, pathLength(path));
            path.getStrokeDashArray().setAll(length, length);
            path.setStrokeDashOffset(length);
            KeyFrame keyFrame = new KeyFrame(Duration.millis(150),
                    new KeyValue(path.strokeDashOffsetProperty(), 0));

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
        return new Point2D(view.getRelativeX(scale) + imageLocationX,
                view.getRelativeY(scale) + imageLocationY);
    }

    @Override
    protected void layoutChildren(double contentX, double contentY, double contentWidth, double contentHeight) {
        super.layoutChildren(contentX, contentY, contentWidth, contentHeight);
        if (imageView.getImage() == null) {
            return;
        }

        pageControls.applyCss();
        if (!hasMarkerSpace()) {
            hideContent();
            return;
        }

        snapshotPane.setVisible(true);
        if (imageTimeline != null && imageTimeline.getStatus() == Animation.Status.RUNNING) {
            return;
        }
        calculateImageBounds();
        snapshotPane.setPrefSize(imageWidth, imageHeight);
        snapshotPane.relocate(imageLocationX, imageLocationY);
        resizeSnapshot();

        layoutAutomaticMarkers();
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
            line.getStrokeDashArray().clear();
            line.setStrokeDashOffset(0);
            markerTextPaneMap.get(view).setOpacity(1);
        });
    }

    private void layoutAutomaticMarkers() {
        if (!hasMarkerSpace()) {
            hideContent();
            return;
        }
        double offsetX = layoutLeft();
        double offsetY = layoutTop();
        double width = layoutWidth();
        double height = layoutHeight();
        List<ContextHelpMarkerLayout.Item> items = new ArrayList<>();
        for (MarkerView view : markerLineMap.keySet()) {
            VBox textBox = markerTextBoxMap.get(view);
            double textWidth = Math.max(1, Math.min(textBox.prefWidth(-1), width * .4));
            double textHeight = Math.max(1, Math.min(textBox.prefHeight(textWidth), height * .4));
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
            items.add(new ContextHelpMarkerLayout.Item(view, calculateMarkerLocation(view).subtract(offsetX, offsetY), textWidth, textHeight,
                    titleWidth, titleHeight, markerLineMap.get(view).getStrokeWidth() / 2));
        }
        List<List<ContextHelpMarkerLayout.Placement>> pages = ContextHelpMarkerLayout.layout(items, width, height,
                new BoundingBox(imageLocationX - offsetX, imageLocationY - offsetY, imageWidth, imageHeight));
        pageCount = pages.size();
        currentPage = Math.max(0, Math.min(currentPage, pageCount - 1));
        boolean multiplePages = pageCount > 1;
        pageControls.setVisible(multiplePages);
        previousPage.setDisable(currentPage == 0);
        nextPage.setDisable(currentPage >= pageCount - 1);
        if (multiplePages) {
            pageControls.applyCss();
            double availableWidth = getSkinnable().getWidth() - leftPadding() - rightPadding();
            updatePageDots(availableWidth);
            pageControls.applyCss();
            double controlsWidth = Math.max(pageControls.minWidth(-1), pageControls.prefWidth(-1));
            if (controlsWidth > availableWidth) {
                hideContent();
                return;
            }
            double controlsHeight = pageControlsHeight();
            pageControls.resizeRelocate(leftPadding() + (availableWidth - controlsWidth) / 2,
                    getSkinnable().getHeight() - bottomPadding() - controlsHeight,
                    controlsWidth, controlsHeight);
            pageControls.toFront();
        }
        Set<MarkerView> visibleMarkers = new HashSet<>();
        if (pageCount > 0) {
            for (ContextHelpMarkerLayout.Placement placement : pages.get(currentPage)) {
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
        for (ContextHelpMarkerLayout.Placement placement : pages.get(currentPage)) {
            MarkerView view = placement.item.view;
            VBox textBox = markerTextBoxMap.get(view);
            boolean aligned = placement.lane != null && placement.lane != ContextHelpMarkerLayout.Lane.TOP;
            if (textBox.getPseudoClassStates().contains(ALIGNED_DESCRIPTION) != aligned) {
                textBox.pseudoClassStateChanged(ALIGNED_DESCRIPTION, aligned);
                textBox.applyCss();
                getSkinnable().requestLayout();
            }
            Point2D anchor = placement.item.anchor;
            double markerWidth = view.prefWidth(-1);
            double markerHeight = view.prefHeight(-1);
            view.resizeRelocate(offsetX + anchor.getX() - markerWidth / 2, offsetY + anchor.getY() - markerHeight / 2,
                    markerWidth, markerHeight);
            Path path = markerLineMap.get(view);
            path.setLayoutX(offsetX);
            path.setLayoutY(offsetY);
            setRoute(path, placement.route);
            ScrollPane textPane = markerTextPaneMap.get(view);
            Bounds bounds = placement.bounds;
            textPane.resizeRelocate(offsetX + bounds.getMinX(), offsetY + bounds.getMinY(),
                    bounds.getWidth(), bounds.getHeight());
        }
    }

    private void updatePageDots(double width) {
        if (pageDots.getChildren().isEmpty()) {
            pageDots.getChildren().add(createPageDot(0));
            dotWindowStart = -1;
        }
        pageDots.applyCss();
        double dotWidth = pageDots.getChildren().stream().map(Region.class::cast)
                .mapToDouble(dot -> Math.max(dot.minWidth(-1), dot.prefWidth(-1))).max().orElse(1);
        Insets insets = pageControls.getInsets();
        double remaining = width - insets.getLeft() - insets.getRight()
                - previousPage.prefWidth(-1) - nextPage.prefWidth(-1) - 2 * pageControls.getSpacing();
        int count = Math.min(pageCount, Math.min(MAX_PAGE_DOTS,
                Math.max(1, (int) ((remaining + pageDots.getSpacing()) / (dotWidth + pageDots.getSpacing())))));
        while (true) {
            int start = Math.max(0, Math.min(currentPage - count / 2, pageCount - count));
            if (start != dotWindowStart || count != dotWindowSize || pageCount != dotsPageCount) {
                boolean restoreFocus = pageDots.getChildren().stream().anyMatch(Node::isFocused);
                pageDots.getChildren().clear();
                for (int i = start; i < start + count; i++) {
                    pageDots.getChildren().add(createPageDot(i));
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
            pageControls.applyCss();
            if (count == 1 || Math.max(pageControls.minWidth(-1), pageControls.prefWidth(-1)) <= width) {
                break;
            }
            count--;
        }
    }

    private Button createPageDot(int page) {
        Button dot = new Button();
        dot.getStyleClass().add("help-page-dot");
        observePageSize(dot);
        Region graphic = new Region();
        graphic.getStyleClass().add("dot");
        observePageSize(graphic);
        dot.setGraphic(graphic);
        dot.setOnAction(evt -> changePage(page));
        return dot;
    }

    private void observePageSize(Region region) {
        ContextHelpView control = getSkinnable();
        InvalidationListener listener = it -> control.requestLayout();
        region.minWidthProperty().addListener(listener);
        region.prefWidthProperty().addListener(listener);
        region.maxWidthProperty().addListener(listener);
        region.minHeightProperty().addListener(listener);
        region.prefHeightProperty().addListener(listener);
        region.maxHeightProperty().addListener(listener);
        region.paddingProperty().addListener(listener);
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
        double contentWidth = layoutWidth();
        double contentHeight = layoutHeight();
        double markerWidth = markerLineMap.keySet().stream().mapToDouble(view -> view.prefWidth(-1)).max().orElse(20);
        double markerHeight = markerLineMap.keySet().stream().mapToDouble(view -> view.prefHeight(-1)).max().orElse(20);
        Insets insets = getSkinnable().getInsets();
        double requestedScale = getSkinnable().getSnapshotScale();
        double preferredScale = Double.isFinite(requestedScale) ? Math.max(.01, Math.min(1, requestedScale)) : .65;
        double preferredWidth = (getSkinnable().getWidth() - insets.getLeft() - insets.getRight()) * preferredScale;
        double preferredHeight = (getSkinnable().getHeight() - insets.getTop() - insets.getBottom()) * preferredScale;
        double width = imageView.getImage().getWidth() + snapshotInsets.getLeft() + snapshotInsets.getRight();
        double height = imageView.getImage().getHeight() + snapshotInsets.getTop() + snapshotInsets.getBottom();
        double scaleX = Math.max(0, Math.min(preferredWidth, contentWidth - markerWidth)) / width;
        double scaleY = Math.max(0, Math.min(preferredHeight, contentHeight - markerHeight)) / height;

        scale = Math.min(scaleX, scaleY);
        imageWidth = width * scale;
        imageHeight = height * scale;
        imageLocationX = layoutLeft() + (contentWidth - imageWidth) / 2;
        imageLocationY = layoutTop() + (contentHeight - imageHeight) / 2;
    }

    private void resizeSnapshot() {
        if (imageView.getImage() == null) {
            return;
        }
        double width = Math.max(0, snapshotPane.getPrefWidth());
        double height = Math.max(0, snapshotPane.getPrefHeight());
        double sx = width / (imageView.getImage().getWidth() + snapshotInsets.getLeft() + snapshotInsets.getRight());
        double sy = height / (imageView.getImage().getHeight() + snapshotInsets.getTop() + snapshotInsets.getBottom());
        Insets border = new Insets(snapshotInsets.getTop() * sy, snapshotInsets.getRight() * sx,
                snapshotInsets.getBottom() * sy, snapshotInsets.getLeft() * sx);
        snapshotPane.setBorder(snapshotWrapped ? new Border(new BorderStroke(getSkinnable().getWrapBorderColor(),
                BorderStrokeStyle.SOLID, CornerRadii.EMPTY,
                new BorderWidths(border.getTop(), border.getRight(), border.getBottom(), border.getLeft()))) : Border.EMPTY);
        snapshotPane.setBackground(snapshotWrapped ? new Background(new BackgroundFill(
                getSkinnable().getWrapBackgroundColor(), CornerRadii.EMPTY, Insets.EMPTY)) : Background.EMPTY);
        snapshotPane.resize(width, height);
        imageView.setFitWidth(Math.max(0, width - border.getLeft() - border.getRight()));
        imageView.setFitHeight(Math.max(0, height - border.getTop() - border.getBottom()));
        imageView.relocate(border.getLeft(), border.getTop());
    }

    private void clipToContent(Node node) {
        Rectangle clip = new Rectangle();
        clip.xProperty().bind(Bindings.subtract(CONTENT_PADDING, node.layoutXProperty()));
        clip.yProperty().bind(Bindings.subtract(CONTENT_PADDING, node.layoutYProperty()));
        clip.widthProperty().bind(Bindings.max(0, getSkinnable().widthProperty().subtract(2 * CONTENT_PADDING)));
        clip.heightProperty().bind(Bindings.max(0, getSkinnable().heightProperty().subtract(2 * CONTENT_PADDING)));
        node.setClip(clip);
    }

    private boolean hasMarkerSpace() {
        double markerWidth = markerLineMap.keySet().stream().mapToDouble(view -> view.prefWidth(-1)).max().orElse(20);
        double markerHeight = markerLineMap.keySet().stream().mapToDouble(view -> view.prefHeight(-1)).max().orElse(20);
        return layoutWidth() > markerWidth && layoutHeight() > markerHeight;
    }

    private void hideContent() {
        snapshotPane.setVisible(false);
        pageControls.setVisible(false);
        markerLineMap.forEach((view, line) -> {
            view.setVisible(false);
            line.setVisible(false);
            markerTextPaneMap.get(view).setVisible(false);
        });
        automaticLayoutInitialized = !markerLineMap.isEmpty();
        displayedMarkers.clear();
    }

    private double strokePadding() {
        return markerLineMap.values().stream().mapToDouble(path -> path.getStrokeWidth() / 2).max().orElse(1.5);
    }

    private double leftPadding() {
        return Math.max(CONTENT_PADDING, getSkinnable().getInsets().getLeft());
    }

    private double rightPadding() {
        return Math.max(CONTENT_PADDING, getSkinnable().getInsets().getRight());
    }

    private double bottomPadding() {
        return Math.max(CONTENT_PADDING, getSkinnable().getInsets().getBottom());
    }

    private double layoutLeft() {
        return leftPadding() + strokePadding();
    }

    private double layoutTop() {
        return Math.max(CONTENT_PADDING, getSkinnable().getInsets().getTop()) + strokePadding();
    }

    private double layoutWidth() {
        return Math.max(0, getSkinnable().getWidth() - leftPadding() - rightPadding() - 2 * strokePadding());
    }

    private double layoutHeight() {
        return Math.max(0, getSkinnable().getHeight() - layoutTop() - bottomPadding()
                - strokePadding() - Math.max(MIN_PAGE_AREA_HEIGHT, pageControlsHeight()));
    }

    private double pageControlsHeight() {
        return Math.max(pageControls.minHeight(-1), pageControls.prefHeight(-1));
    }

    private static Insets nonNegativeInsets(Insets insets) {
        if (insets == null) {
            return Insets.EMPTY;
        }
        return new Insets(Math.max(0, insets.getTop()), Math.max(0, insets.getRight()),
                Math.max(0, insets.getBottom()), Math.max(0, insets.getLeft()));
    }

    static class MarkerView extends Region {

        private final HelpMarker marker;
        private final Bounds targetBounds;
        private final Bounds nodeBounds;
        private final Insets insets;
        private InvalidationListener callbackListener;

        MarkerView(HelpMarker marker, Bounds targetBounds, Bounds nodeBounds, Insets insets) {
            this.marker = marker;
            this.targetBounds = targetBounds;
            this.nodeBounds = nodeBounds;
            this.insets = insets;
            getStyleClass().add("marker-view");
        }

        void installInteraction(ContextHelpView pane, Node node) {
            callbackListener = observable -> pseudoClassStateChanged(CLICKABLE, pane.getOnMarkerClicked() != null);
            pane.onMarkerClickedProperty().addListener(new WeakInvalidationListener(callbackListener));
            callbackListener.invalidated(pane.onMarkerClickedProperty());
            setOnMouseClicked(event -> {
                BiConsumer<Node, HelpMarker> callback = pane.getOnMarkerClicked();
                if (event.getButton() == MouseButton.PRIMARY && callback != null) {
                    callback.accept(node, marker);
                }
            });
        }

        HelpMarker getMarker() {
            return marker;
        }

        double getRelativeX(double scale) {
            return (nodeBounds.getMinX() - targetBounds.getMinX()
                    + insets.getLeft() + nodeBounds.getWidth() / 2) * scale;
        }

        double getRelativeY(double scale) {
            return (nodeBounds.getMinY() - targetBounds.getMinY()
                    + insets.getTop() + nodeBounds.getHeight() / 2) * scale;
        }
    }
}
