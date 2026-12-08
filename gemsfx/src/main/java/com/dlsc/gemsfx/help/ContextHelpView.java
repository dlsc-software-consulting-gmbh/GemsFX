package com.dlsc.gemsfx.help;

import com.dlsc.gemsfx.skins.ContextHelpViewSkin;
import com.dlsc.gemsfx.util.AccessibilityUtil;
import javafx.animation.FadeTransition;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.util.Duration;

import java.util.Objects;
import java.util.function.BiConsumer;

/**
 * An overlay that displays a snapshot of a target node with explanatory markers.
 * Call {@link #showHelp(Node)} with the node to snapshot. The pane discovers
 * {@link HelpMarker} instances stored under {@link #HELP_CONTEXT_KEY} in the
 * property maps of the target and its descendants.
 * Annotations are automatically arranged in lanes around the snapshot and
 * split into pages when necessary.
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

    private final ReadOnlyObjectWrapper<Node> helpTarget = new ReadOnlyObjectWrapper<>(this, "helpTarget");
    private final BooleanProperty wrapped = new SimpleBooleanProperty(this, "wrapped");
    private final ObjectProperty<Paint> wrapPaint = new SimpleObjectProperty<>(this, "wrapPaint", Color.WHITE);
    private final ObjectProperty<BiConsumer<Node, HelpMarker>> onMarkerClicked =
            new SimpleObjectProperty<>(this, "onMarkerClicked");
    private FadeTransition fadeTransition;

    /**
     * Constructs a new context help view.
     */
    public ContextHelpView() {
        getStyleClass().add("context-help-view");
        AccessibilityUtil.setRole(this, AccessibleRole.PARENT);
        setVisible(false);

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

    /**
     * Whether the snapshot is surrounded by a colored border. This setting is
     * applied when {@link #showHelp(Node)} is called.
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

    /**
     * The paint used behind a wrapped snapshot. This setting is applied when
     * {@link #showHelp(Node)} is called.
     *
     * @return the wrap paint property
     */
    public final ObjectProperty<Paint> wrapPaintProperty() {
        return wrapPaint;
    }

    public final Paint getWrapPaint() {
        return wrapPaint.get();
    }

    public final void setWrapPaint(Paint wrapPaint) {
        this.wrapPaint.set(wrapPaint);
    }

    /**
     * Describes one annotated location in a context help view.
     */
    public static class HelpMarker {

        private final StringProperty title = new SimpleStringProperty(this, "title", "Title");
        private final StringProperty description = new SimpleStringProperty(this, "description", "");
        private final StringProperty url = new SimpleStringProperty(this, "url");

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
