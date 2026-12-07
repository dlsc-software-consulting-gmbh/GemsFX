package com.dlsc.gemsfx.help;

import com.dlsc.gemsfx.skins.HelpPaneSkin;
import com.dlsc.gemsfx.util.AccessibilityUtil;
import javafx.animation.FadeTransition;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.util.Duration;

import java.util.Objects;

/**
 * An overlay that displays a snapshot of a target node with explanatory markers.
 * Call {@link #showHelp(Node)} with the node to snapshot. The pane discovers
 * {@link HelpMarker} instances stored under {@link #HELP_CONTEXT_KEY} in the
 * property maps of the target and its descendants.
 *
 * <pre>{@code
 * HelpMarker.create(field)
 *         .withTitle("Name")
 *         .withDescription("Enter your name.");
 * helpPane.showHelp(form);
 * }</pre>
 */
public class HelpPane extends Control {

    /**
     * The node property key used to associate a {@link HelpMarker} with a node.
     */
    public static final String HELP_CONTEXT_KEY = "help.context";

    private final ReadOnlyObjectWrapper<Node> helpTarget = new ReadOnlyObjectWrapper<>(this, "helpTarget");
    private final BooleanProperty wrapped = new SimpleBooleanProperty(this, "wrapped");
    private final ObjectProperty<Paint> wrapPaint = new SimpleObjectProperty<>(this, "wrapPaint", Color.WHITE);
    private final DoubleProperty offsetInPixels = new SimpleDoubleProperty(this, "offsetInPixels", 60);
    private final BooleanProperty automaticLayout = new SimpleBooleanProperty(this, "automaticLayout", true);
    private FadeTransition fadeTransition;

    /**
     * Constructs a new help pane.
     */
    public HelpPane() {
        getStyleClass().add("help-pane");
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
        return Objects.requireNonNull(HelpPane.class.getResource("help-pane.css")).toExternalForm();
    }

    @Override
    protected Skin<?> createDefaultSkin() {
        return new HelpPaneSkin(this);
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
     * Whether marker annotations are placed automatically. Automatic layout
     * groups annotations into lanes around the snapshot and splits crowded
     * views into pages. It ignores individual marker placement settings.
     * When disabled, all markers use their manual settings.
     *
     * @return the automatic layout property
     */
    public final BooleanProperty automaticLayoutProperty() {
        return automaticLayout;
    }

    public final boolean isAutomaticLayout() {
        return automaticLayout.get();
    }

    public final void setAutomaticLayout(boolean automaticLayout) {
        this.automaticLayout.set(automaticLayout);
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
     * The pixel offset applied to the lines that point from markers to the
     * edge of the target-node snapshot in manual layout mode.
     *
     * @return the line offset property
     */
    public final DoubleProperty offsetInPixelsProperty() {
        return offsetInPixels;
    }

    public final double getOffsetInPixels() {
        return offsetInPixels.get();
    }

    public final void setOffsetInPixels(double offsetInPixels) {
        this.offsetInPixels.set(offsetInPixels);
    }

    /**
     * Describes one annotated location in a help pane.
     */
    public static class HelpMarker {

        /**
         * The direction in which a marker line extends from the target snapshot
         * in manual layout mode.
         */
        public enum Direction {
            /**
             * Extends the line upward.
             */
            UP,
            /**
             * Extends the line downward.
             */
            DOWN,
            /**
             * Extends the line to the right.
             */
            RIGHT,
            /**
             * Extends the line to the left.
             */
            LEFT
        }

        private Direction lineDirection = Direction.UP;
        private Side textLocation = Side.RIGHT;
        private Pos handleLocation = Pos.CENTER;
        private final StringProperty title = new SimpleStringProperty(this, "title", "Title");
        private final StringProperty description = new SimpleStringProperty(this, "description", "");
        private double offset = 1;
        private final StringProperty url = new SimpleStringProperty(this, "url");

        /**
         * Constructs a new marker with the default settings.
         */
        public HelpMarker() {
        }

        /**
         * Creates a marker and associates it with the target node. An existing
         * value under {@link HelpPane#HELP_CONTEXT_KEY} is replaced.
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
         * Returns the direction in which the marker line extends.
         *
         * @return the line direction
         */
        public Direction getLineDirection() {
            return lineDirection;
        }

        /**
         * Sets the direction in which the marker line extends in manual layout mode.
         *
         * @param lineDirection the line direction
         * @return this marker
         */
        public HelpMarker withLineDirection(Direction lineDirection) {
            this.lineDirection = lineDirection;
            return this;
        }

        /**
         * Returns the location of the text relative to the marker line.
         *
         * @return the text location
         */
        public Side getTextLocation() {
            return textLocation;
        }

        /**
         * Sets the location of the text relative to the marker line in manual layout mode.
         *
         * @param textLocation the text location
         * @return this marker
         */
        public HelpMarker withTextLocation(Side textLocation) {
            this.textLocation = textLocation;
            return this;
        }

        /**
         * Returns the position of the circular handle on the annotated node.
         *
         * @return the handle position
         */
        public Pos getHandleLocation() {
            return handleLocation;
        }

        /**
         * Sets the position of the circular handle on the annotated node in manual layout mode.
         *
         * @param handleLocation the handle position
         * @return this marker
         */
        public HelpMarker withHandleLocation(Pos handleLocation) {
            this.handleLocation = handleLocation;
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

        /**
         * Returns the marker's line offset multiplier.
         *
         * @return the offset multiplier
         */
        public double getOffset() {
            return offset;
        }

        /**
         * Sets the marker's line offset multiplier in manual layout mode.
         *
         * @param offset the offset multiplier
         * @return this marker
         */
        public HelpMarker withOffset(double offset) {
            this.offset = offset;
            return this;
        }
    }

}
