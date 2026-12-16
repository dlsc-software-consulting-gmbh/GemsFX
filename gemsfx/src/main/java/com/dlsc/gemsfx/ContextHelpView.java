package com.dlsc.gemsfx;

import com.dlsc.gemsfx.skins.ContextHelpViewSkin;
import com.dlsc.gemsfx.util.AccessibilityUtil;
import javafx.animation.FadeTransition;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.css.CssMetaData;
import javafx.css.SimpleStyleableBooleanProperty;
import javafx.css.SimpleStyleableDoubleProperty;
import javafx.css.SimpleStyleableObjectProperty;
import javafx.css.Styleable;
import javafx.css.StyleablePropertyFactory;
import javafx.geometry.Insets;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.util.Duration;

import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * An overlay that displays a snapshot of a target node with explanatory markers.
 * Call {@link #showHelp(Node)} with the node to snapshot. The pane discovers
 * {@link HelpMarker} instances stored under {@link #HELP_CONTEXT_KEY} in the
 * property maps of the target and its descendants. Alternatively, nodes can
 * provide String values under {@link #CONTEXT_HELP_TITLE} and
 * {@link #CONTEXT_HELP_DESCRIPTION}, with an optional {@link #CONTEXT_HELP_URL}.
 * An explicitly attached marker takes precedence over these values.
 * Annotations are automatically arranged in lanes around the snapshot and
 * split into pages when necessary.
 *
 * <p>Invisible and fully transparent subtrees are skipped. Markers outside the
 * snapshot, scene, or an ancestor clip are omitted; partially clipped markers
 * point to their visible bounds. Clipping is approximated with axis-aligned
 * bounds and does not account for occlusion by other nodes. Marker positions and
 * eligible nodes are captured when the snapshot is taken. Call
 * {@code showHelp} again to reflect subsequent changes.
 * {@link com.dlsc.gemsfx.util.ContextHelpAvailable} checks for any marker in
 * the tree, including markers excluded from the displayed help.
 *
 * <p>Snapshot appearance can be styled with these CSS properties:
 * <table class="striped">
 * <caption>Snapshot CSS properties</caption>
 * <thead><tr><th>Property</th><th>Default</th><th>Description</th></tr></thead>
 * <tbody>
 * <tr><td>{@code -fx-wrapped}</td><td>{@code true}</td><td>Show a border and background around the snapshot.</td></tr>
 * <tr><td>{@code -fx-wrap-border-color}</td><td>{@code white}</td><td>Wrapping border paint.</td></tr>
 * <tr><td>{@code -fx-wrap-background-color}</td><td>{@code transparent}</td><td>Paint behind the screenshot.</td></tr>
 * <tr><td>{@code -fx-wrap-insets}</td><td>{@code 10 10 10 10}</td><td>Snapshot wrapping insets.</td></tr>
 * <tr><td>{@code -fx-snapshot-scale}</td><td>{@code 0.65}</td><td>Preferred fraction of the view occupied by the snapshot.</td></tr>
 * <tr><td>{@code -fx-reflection-fraction}</td><td>{@code 0.45}</td><td>Fraction of the image reflected.</td></tr>
 * <tr><td>{@code -fx-reflection-top-offset}</td><td>{@code 20}</td><td>Gap before the reflection.</td></tr>
 * <tr><td>{@code -fx-reflection-top-opacity}</td><td>{@code 0.25}</td><td>Opacity at the top of the reflection.</td></tr>
 * <tr><td>{@code -fx-reflection-bottom-opacity}</td><td>{@code 0}</td><td>Opacity at the bottom of the reflection.</td></tr>
 * </tbody>
 * </table>
 * Wrapping and border widths take effect the next time a snapshot is taken.
 * Border and background paints update the displayed wrapper. Scale and
 * reflection changes apply to the currently displayed snapshot. Setting
 * {@code -fx-reflection-fraction} to zero hides the reflection. The
 * {@code snapshot} style class on the wrapping StackPane can also be used to
 * replace the effect entirely. Its ImageView has the {@code snapshot-image} style class.
 *
 * <p>The stylesheet exposes {@code background}, {@code snapshot},
 * {@code marker-view}, {@code marker-line}, {@code text-scroll-pane}, {@code text-box}, {@code title},
 * {@code description}, {@code link-icon}, {@code help-page-controls},
 * {@code help-page-arrow}, {@code help-page-dots}, {@code help-page-dot},
 * and {@code dot} style classes under {@code context-help-view}. Marker
 * {@code :clickable:hover}, pagination {@code :selected}, and text-box
 * {@code :aligned-description} pseudo-classes support state-specific styles.
 * The content retains at least 20 pixels of edge padding regardless of styling.
 *
 * <pre>{@code
 * .context-help-view {
 *     -fx-wrapped: true;
 *     -fx-wrap-border-color: #28334a;
 *     -fx-snapshot-scale: 0.6;
 * }
 * .context-help-view .marker-line {
 *     -fx-stroke: deepskyblue;
 * }
 * }</pre>
 *
 * <pre>{@code
 * HelpMarker.create(field)
 *         .withTitle("Name")
 *         .withDescription("Enter your name.");
 * contextHelpView.showHelp(form);
 * }</pre>
 */
public class ContextHelpView extends Control {

    /**
     * The node property key used to associate a {@link HelpMarker} with a node.
     */
    public static final String HELP_CONTEXT_KEY = "help.context";

    /**
     * The node property key for a String help title. A String description is
     * also required when no explicit {@link HelpMarker} is attached.
     */
    public static final String CONTEXT_HELP_TITLE = "CONTEXT_HELP_TITLE";

    /**
     * The node property key for a String help description. A String title is
     * also required when no explicit {@link HelpMarker} is attached.
     */
    public static final String CONTEXT_HELP_DESCRIPTION = "CONTEXT_HELP_DESCRIPTION";

    /**
     * The node property key for an optional String help URL.
     */
    public static final String CONTEXT_HELP_URL = "CONTEXT_HELP_URL";

    private FadeTransition fadeTransition;

    /**
     * Constructs a new context help view.
     */
    public ContextHelpView() {
        getStyleClass().add("context-help-view");
        AccessibilityUtil.setRole(this, AccessibleRole.PARENT);
        setVisible(false);
        snapshotScale.addListener(it -> requestLayout());

        helpTarget.addListener(it -> Platform.runLater(() -> {
            if (fadeTransition != null) {
                fadeTransition.stop();
            }

            if (getHelpTarget() != null) {
                setVisible(true);
                setOpacity(0);
            }

            fadeTransition = new FadeTransition(Duration.millis(150), this);
            fadeTransition.setToValue(getHelpTarget() != null ? 1 : 0);
            if (getHelpTarget() == null) {
                fadeTransition.setOnFinished(evt -> setVisible(false));
            }
            fadeTransition.play();
        }));
    }

    @Override
    public String getUserAgentStylesheet() {
        return Objects.requireNonNull(ContextHelpView.class.getResource("context-help-view.css")).toExternalForm();
    }

    @Override
    protected Skin<?> createDefaultSkin() {
        return new ContextHelpViewSkin(this);
    }

    private final ReadOnlyObjectWrapper<Node> helpTarget = new ReadOnlyObjectWrapper<>(this, "helpTarget");

    /**
     * The node whose snapshot and help markers are currently displayed.
     *
     * @return the help target property
     */
    public final ReadOnlyObjectProperty<Node> helpTargetProperty() {
        return helpTarget.getReadOnlyProperty();
    }

    public final Node getHelpTarget() {
        return helpTarget.get();
    }

    /**
     * Shows help for a node and its descendants. Calling this again for the
     * same node refreshes the snapshot and its markers. The node must be
     * attached to a scene and laid out before it is shown. Call this method on
     * the JavaFX application thread.
     *
     * @param node the node to snapshot
     * @throws NullPointerException if {@code node} is null
     */
    public final void showHelp(Node node) {
        Objects.requireNonNull(node, "node");
        if (helpTarget.get() == node) {
            helpTarget.set(null);
        }
        helpTarget.set(node);
    }

    /**
     * Hides the help overlay.
     */
    public final void hideHelp() {
        helpTarget.set(null);
    }

    private final ObjectProperty<BiConsumer<Node, HelpMarker>> onMarkerClicked = new SimpleObjectProperty<>(this, "onMarkerClicked");

    /**
     * The optional callback invoked when a marker is clicked with the primary
     * mouse button. It receives the original live node followed by its marker.
     * The callback may hide the context help view and highlight the node as needed.
     *
     * @return the marker click callback property
     */
    public final ObjectProperty<BiConsumer<Node, HelpMarker>> onMarkerClickedProperty() {
        return onMarkerClicked;
    }

    public final BiConsumer<Node, HelpMarker> getOnMarkerClicked() {
        return onMarkerClicked.get();
    }

    public final void setOnMarkerClicked(BiConsumer<Node, HelpMarker> callback) {
        onMarkerClicked.set(callback);
    }

    private final ObjectProperty<Predicate<Node>> traversalPredicate = new SimpleObjectProperty<>(this, "traversalPredicate");

    /**
     * An optional filter applied to each node when help is shown. Returning
     * {@code false} excludes the node and its entire subtree. A {@code null}
     * predicate imposes no additional restriction. Changes apply on the next
     * call to {@link #showHelp(Node)}.
     *
     * @return the traversal predicate property
     */
    public final ObjectProperty<Predicate<Node>> traversalPredicateProperty() {
        return traversalPredicate;
    }

    public final Predicate<Node> getTraversalPredicate() {
        return traversalPredicate.get();
    }

    public final void setTraversalPredicate(Predicate<Node> predicate) {
        traversalPredicate.set(predicate);
    }

    private final SimpleStyleableBooleanProperty wrapped = new SimpleStyleableBooleanProperty(WRAPPED, this, "wrapped", true);

    /**
     * Whether the snapshot is surrounded by a colored border. This setting is
     * applied when {@link #showHelp(Node)} is called. CSS: {@code -fx-wrapped}.
     *
     * @return the wrapped property
     */
    public final BooleanProperty wrappedProperty() {
        return wrapped;
    }

    public final boolean isWrapped() {
        return wrapped.get();
    }

    public final void setWrapped(boolean wrapped) {
        this.wrapped.set(wrapped);
    }

    private final SimpleStyleableObjectProperty<Paint> wrapBorderColor = new SimpleStyleableObjectProperty<>(WRAP_BORDER_COLOR, this, "wrapBorderColor", Color.GREY);

    /**
     * The border paint of the wrapping StackPane. CSS: {@code -fx-wrap-border-color}.
     *
     * @return the wrapping border paint property
     */
    public final ObjectProperty<Paint> wrapBorderColorProperty() {
        return wrapBorderColor;
    }

    public final Paint getWrapBorderColor() {
        return wrapBorderColor.get();
    }

    public final void setWrapBorderColor(Paint paint) {
        wrapBorderColor.set(paint);
    }

    private final SimpleStyleableObjectProperty<Paint> wrapBackgroundColor = new SimpleStyleableObjectProperty<>(WRAP_BACKGROUND_COLOR, this, "wrapBackgroundColor", Color.WHITE);

    /**
     * The background paint behind the screenshot, visible through transparent
     * pixels when wrapping is enabled. CSS: {@code -fx-wrap-background-color}.
     *
     * @return the wrapping background paint property
     */
    public final ObjectProperty<Paint> wrapBackgroundColorProperty() {
        return wrapBackgroundColor;
    }

    public final Paint getWrapBackgroundColor() {
        return wrapBackgroundColor.get();
    }

    public final void setWrapBackgroundColor(Paint paint) {
        wrapBackgroundColor.set(paint);
    }

    private final SimpleStyleableObjectProperty<Insets> wrapInsets = new SimpleStyleableObjectProperty<>(WRAP_INSETS, this, "wrapInsets", new Insets(10));

    /**
     * The border widths around a wrapped snapshot, applied when help is next shown.
     * Negative values are treated as zero. CSS: {@code -fx-wrap-insets}.
     *
     * @return the snapshot wrapping insets
     */
    public final ObjectProperty<Insets> wrapInsetsProperty() {
        return wrapInsets;
    }

    public final Insets getWrapInsets() {
        return wrapInsets.get();
    }

    public final void setWrapInsets(Insets value) {
        wrapInsets.set(value);
    }

    private final SimpleStyleableDoubleProperty snapshotScale = new SimpleStyleableDoubleProperty(SNAPSHOT_SCALE, this, "snapshotScale", .65);

    /**
     * The preferred fraction of the view used for the snapshot, limited to
     * {@code 0.01} through {@code 1}. Non-finite values use the default of
     * {@code 0.65}. CSS: {@code -fx-snapshot-scale}.
     *
     * @return the snapshot scale property
     */
    public final DoubleProperty snapshotScaleProperty() {
        return snapshotScale;
    }

    public final double getSnapshotScale() {
        return snapshotScale.get();
    }

    public final void setSnapshotScale(double value) {
        snapshotScale.set(value);
    }

    private final SimpleStyleableDoubleProperty reflectionFraction = new SimpleStyleableDoubleProperty(REFLECTION_FRACTION, this, "reflectionFraction", .45);

    /**
     * The reflected portion of the snapshot. CSS: {@code -fx-reflection-fraction}.
     *
     * @return the reflection fraction property
     */
    public final DoubleProperty reflectionFractionProperty() {
        return reflectionFraction;
    }

    public final double getReflectionFraction() {
        return reflectionFraction.get();
    }

    public final void setReflectionFraction(double value) {
        reflectionFraction.set(value);
    }

    private final SimpleStyleableDoubleProperty reflectionTopOffset = new SimpleStyleableDoubleProperty(REFLECTION_TOP_OFFSET, this, "reflectionTopOffset", 20d);

    /**
     * The gap before the snapshot reflection. CSS: {@code -fx-reflection-top-offset}.
     *
     * @return the reflection top offset property
     */
    public final DoubleProperty reflectionTopOffsetProperty() {
        return reflectionTopOffset;
    }

    public final double getReflectionTopOffset() {
        return reflectionTopOffset.get();
    }

    public final void setReflectionTopOffset(double value) {
        reflectionTopOffset.set(value);
    }

    private final SimpleStyleableDoubleProperty reflectionTopOpacity = new SimpleStyleableDoubleProperty(REFLECTION_TOP_OPACITY, this, "reflectionTopOpacity", .25);

    /**
     * The opacity at the top of the reflection. CSS: {@code -fx-reflection-top-opacity}.
     *
     * @return the reflection top opacity property
     */
    public final DoubleProperty reflectionTopOpacityProperty() {
        return reflectionTopOpacity;
    }

    public final double getReflectionTopOpacity() {
        return reflectionTopOpacity.get();
    }

    public final void setReflectionTopOpacity(double value) {
        reflectionTopOpacity.set(value);
    }

    private final SimpleStyleableDoubleProperty reflectionBottomOpacity = new SimpleStyleableDoubleProperty(REFLECTION_BOTTOM_OPACITY, this, "reflectionBottomOpacity", 0d);

    /**
     * The opacity at the bottom of the reflection. CSS: {@code -fx-reflection-bottom-opacity}.
     *
     * @return the reflection bottom opacity property
     */
    public final DoubleProperty reflectionBottomOpacityProperty() {
        return reflectionBottomOpacity;
    }

    public final double getReflectionBottomOpacity() {
        return reflectionBottomOpacity.get();
    }

    public final void setReflectionBottomOpacity(double value) {
        reflectionBottomOpacity.set(value);
    }

    private static final StyleablePropertyFactory<ContextHelpView> CSS =
            new StyleablePropertyFactory<>(Control.getClassCssMetaData());
    private static final CssMetaData<ContextHelpView, Boolean> WRAPPED =
            CSS.createBooleanCssMetaData("-fx-wrapped", view -> view.wrapped, true);
    private static final CssMetaData<ContextHelpView, Paint> WRAP_BORDER_COLOR =
            CSS.createPaintCssMetaData("-fx-wrap-border-color", view -> view.wrapBorderColor, Color.GREY);
    private static final CssMetaData<ContextHelpView, Paint> WRAP_BACKGROUND_COLOR =
            CSS.createPaintCssMetaData("-fx-wrap-background-color", view -> view.wrapBackgroundColor, Color.WHITE);
    private static final CssMetaData<ContextHelpView, Insets> WRAP_INSETS =
            CSS.createInsetsCssMetaData("-fx-wrap-insets", view -> view.wrapInsets, new Insets(10));
    private static final CssMetaData<ContextHelpView, Number> SNAPSHOT_SCALE =
            CSS.createSizeCssMetaData("-fx-snapshot-scale", view -> view.snapshotScale, .65);
    private static final CssMetaData<ContextHelpView, Number> REFLECTION_FRACTION =
            CSS.createSizeCssMetaData("-fx-reflection-fraction", view -> view.reflectionFraction, .45);
    private static final CssMetaData<ContextHelpView, Number> REFLECTION_TOP_OFFSET =
            CSS.createSizeCssMetaData("-fx-reflection-top-offset", view -> view.reflectionTopOffset, 20);
    private static final CssMetaData<ContextHelpView, Number> REFLECTION_TOP_OPACITY =
            CSS.createSizeCssMetaData("-fx-reflection-top-opacity", view -> view.reflectionTopOpacity, .25);
    private static final CssMetaData<ContextHelpView, Number> REFLECTION_BOTTOM_OPACITY =
            CSS.createSizeCssMetaData("-fx-reflection-bottom-opacity", view -> view.reflectionBottomOpacity, 0);

    /**
     * Returns the CSS metadata supported by this class.
     *
     * @return the CSS metadata
     */
    public static List<CssMetaData<? extends Styleable, ?>> getClassCssMetaData() {
        return CSS.getCssMetaData();
    }

    @Override
    protected List<CssMetaData<? extends Styleable, ?>> getControlCssMetaData() {
        return getClassCssMetaData();
    }

    /**
     * Describes one annotated location in a context help view.
     */
    public static class HelpMarker {

        /**
         * Constructs a new marker with the default settings.
         */
        public HelpMarker() {
        }

        /**
         * Creates a marker and associates it with the target node. An existing
         * value under {@link ContextHelpView#HELP_CONTEXT_KEY} is replaced.
         *
         * @param targetNode the node to annotate
         * @return a new marker
         * @throws NullPointerException if {@code targetNode} is null
         */
        public static HelpMarker create(Node targetNode) {
            HelpMarker marker = new HelpMarker();
            Objects.requireNonNull(targetNode, "targetNode").getProperties().put(HELP_CONTEXT_KEY, marker);
            return marker;
        }

        /**
         * Resolves the help marker for a node. An explicit marker under
         * {@link ContextHelpView#HELP_CONTEXT_KEY} takes precedence. Otherwise,
         * String title and description values produce a new, unattached marker.
         * Empty Strings are accepted; a missing or non-String URL is ignored.
         *
         * @param node the node to inspect
         * @return the explicit or temporary marker, or null if help is absent
         * @throws NullPointerException if {@code node} is null
         */
        public static HelpMarker get(Node node) {
            Objects.requireNonNull(node, "node");
            if (!node.hasProperties()) {
                return null;
            }
            Object value = node.getProperties().get(HELP_CONTEXT_KEY);
            if (value instanceof HelpMarker) {
                return (HelpMarker) value;
            }
            Object title = node.getProperties().get(CONTEXT_HELP_TITLE);
            Object description = node.getProperties().get(CONTEXT_HELP_DESCRIPTION);
            if (title instanceof String && description instanceof String) {
                Object url = node.getProperties().get(CONTEXT_HELP_URL);
                return new HelpMarker().withTitle((String) title).withDescription((String) description)
                        .withURL(url instanceof String ? (String) url : null);
            }
            return null;
        }

        private final StringProperty url = new SimpleStringProperty(this, "url");

        /**
         * The optional web link. If valid, a link icon is displayed.
         *
         * @return the URL property
         */
        public final StringProperty urlProperty() {
            return url;
        }

        public final String getUrl() {
            return url.get();
        }

        /**
         * Configures the optional web link.
         *
         * @param url the web link
         * @return this marker
         */
        public final HelpMarker withURL(String url) {
            this.url.set(url);
            return this;
        }

        private final StringProperty title = new SimpleStringProperty(this, "title", "Title");

        /**
         * The marker title.
         *
         * @return the title property
         */
        public final StringProperty titleProperty() {
            return title;
        }

        public final String getTitle() {
            return title.get();
        }

        /**
         * Configures the marker title.
         *
         * @param title the title
         * @return this marker
         */
        public final HelpMarker withTitle(String title) {
            this.title.set(title);
            return this;
        }

        private final StringProperty description = new SimpleStringProperty(this, "description", "");

        /**
         * The marker description.
         *
         * @return the description property
         */
        public final StringProperty descriptionProperty() {
            return description;
        }

        public final String getDescription() {
            return description.get();
        }

        /**
         * Configures the marker description.
         *
         * @param description the description
         * @return this marker
         */
        public final HelpMarker withDescription(String description) {
            this.description.set(description);
            return this;
        }
    }
}
