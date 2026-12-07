package com.dlsc.gemsfx.help;

import com.dlsc.gemsfx.skins.HelpPaneSkin;
import com.dlsc.gemsfx.util.AccessibilityUtil;
import javafx.animation.FadeTransition;
import javafx.application.Platform;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.util.Duration;

import java.util.List;
import java.util.Objects;

/**
 * An overlay that displays a snapshot of a target node with explanatory markers.
 * The target and markers are supplied through a {@link HelpContext}.
 */
public class HelpPane extends Control {

    private final ObjectProperty<HelpContext> context = new SimpleObjectProperty<>(this, "context");
    private final DoubleProperty offsetInPixels = new SimpleDoubleProperty(this, "offsetInPixels", 60);
    private FadeTransition fadeTransition;

    /**
     * Constructs a new help pane.
     */
    public HelpPane() {
        getStyleClass().add("help-pane");
        AccessibilityUtil.setRole(this, AccessibleRole.PARENT);
        setVisible(false);

        context.addListener(it -> Platform.runLater(() -> {
            if (fadeTransition != null) {
                fadeTransition.stop();
            }

            if (getContext() != null) {
                setVisible(true);
                setOpacity(0);
            }

            fadeTransition = new FadeTransition(Duration.millis(150), this);
            fadeTransition.setToValue(getContext() != null ? 1 : 0);
            if (getContext() == null) {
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
     * The help context containing the target node and markers to display.
     *
     * @return the help context property
     */
    public final ObjectProperty<HelpContext> contextProperty() {
        return context;
    }

    public final HelpContext getContext() {
        return context.get();
    }

    public final void setContext(HelpContext context) {
        this.context.set(context);
    }

    /**
     * The pixel offset applied to the lines that point from markers to the
     * edge of the target-node snapshot.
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
         * The direction in which a marker line extends from the target snapshot.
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

        private String selector;
        private Direction lineDirection = Direction.UP;
        private Side textLocation = Side.RIGHT;
        private Pos handleLocation = Pos.CENTER;
        private String title = "Title";
        private String description = "";
        private double offset = 1;
        private String url;

        /**
         * Constructs a new marker with the default settings.
         */
        public HelpMarker() {
        }

        /**
         * Creates a marker for fluent configuration.
         *
         * @return a new marker
         */
        public static HelpMarker create() {
            return new HelpMarker();
        }

        /**
         * Returns the optional web link.
         *
         * @return the web link, or {@code null} if none is set
         */
        public String getUrl() {
            return url;
        }

        /**
         * Sets the optional web link. If set, a link icon is displayed.
         *
         * @param url the web link
         * @return this marker
         */
        public HelpMarker setUrl(String url) {
            this.url = url;
            return this;
        }

        /**
         * Returns the selector used to find the node annotated by this marker.
         * The selector must include its prefix, such as {@code .style} or {@code #id}.
         *
         * @return the node selector
         */
        public String getSelector() {
            return selector;
        }

        /**
         * Sets the selector used to find the node annotated by this marker.
         *
         * @param selector a CSS selector, including its prefix
         * @return this marker
         */
        public HelpMarker setSelector(String selector) {
            this.selector = selector;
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
         * Sets the direction in which the marker line extends.
         *
         * @param lineDirection the line direction
         * @return this marker
         */
        public HelpMarker setLineDirection(Direction lineDirection) {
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
         * Sets the location of the text relative to the marker line.
         *
         * @param textLocation the text location
         * @return this marker
         */
        public HelpMarker setTextLocation(Side textLocation) {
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
         * Sets the position of the circular handle on the annotated node.
         *
         * @param handleLocation the handle position
         * @return this marker
         */
        public HelpMarker setHandleLocation(Pos handleLocation) {
            this.handleLocation = handleLocation;
            return this;
        }

        /**
         * Returns the marker title.
         *
         * @return the title
         */
        public String getTitle() {
            return title;
        }

        /**
         * Sets the marker title.
         *
         * @param title the title
         * @return this marker
         */
        public HelpMarker setTitle(String title) {
            this.title = title;
            return this;
        }

        /**
         * Returns the marker description.
         *
         * @return the description
         */
        public String getDescription() {
            return description;
        }

        /**
         * Sets the marker description.
         *
         * @param description the description
         * @return this marker
         */
        public HelpMarker setDescription(String description) {
            this.description = description;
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
         * Sets the marker's line offset multiplier.
         *
         * @param offset the offset multiplier
         * @return this marker
         */
        public HelpMarker setOffset(double offset) {
            this.offset = offset;
            return this;
        }
    }

    /**
     * Supplies the target node and markers displayed by a {@link HelpPane}.
     */
    public interface HelpContext {

        /**
         * Returns the node to snapshot and annotate.
         *
         * @return the target node
         */
        Node getHelpTargetNode();

        /**
         * Returns the markers to display.
         *
         * @return the help markers
         */
        List<HelpMarker> getHelpMarkers();

        /**
         * Determines whether the snapshot target is surrounded by a colored border.
         *
         * @return {@code true} to wrap the target
         */
        default boolean isWrapped() {
            return false;
        }

        /**
         * Returns the paint used behind a wrapped snapshot target.
         *
         * @return the wrap paint
         */
        default Paint getWrapPaint() {
            return Color.WHITE;
        }
    }
}
