package com.dlsc.gemsfx;

import com.dlsc.gemsfx.util.AccessibilityUtil;
import com.dlsc.gemsfx.util.ResourceBundleManager.BundleType;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.EventHandler;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * A modal guided tour displayed over a subtree of a scene. Place this overlay
 * above the application content in a {@link javafx.scene.layout.StackPane},
 * add steps and call {@link #start()}. The application decides when to show
 * the tour and whether to remember its completion.
 */
public class IntroductionOverlay extends Pane {

    /**
     * A tour step with either a title and description or custom content.
     * Targets are resolved when the step is displayed. A missing, invisible,
     * or off-screen target results in a centered card without a highlight.
     */
    public static final class Step {
        private final String title;
        private final String description;
        private final Node content;
        private final Supplier<Node> target;

        /**
         * Creates a step with standard text content.
         *
         * @param title step title
         * @param description step description
         * @param target supplier of the highlighted node; may return null
         */
        public Step(String title, String description, Supplier<Node> target) {
            this.title = Objects.requireNonNull(title, "title");
            this.description = Objects.requireNonNull(description, "description");
            this.content = null;
            this.target = Objects.requireNonNull(target, "target");
        }

        /**
         * Creates a step with custom content. The node must not already have a
         * parent when the step is displayed.
         *
         * @param content custom content
         * @param target supplier of the highlighted node; may return null
         */
        public Step(Node content, Supplier<Node> target) {
            this.title = null;
            this.description = null;
            this.content = Objects.requireNonNull(content, "content");
            this.target = Objects.requireNonNull(target, "target");
        }
    }

    private final ObservableList<Step> steps = FXCollections.observableArrayList();
    private List<Step> activeSteps = List.of();
    private final Region top = veil();
    private final Region bottom = veil();
    private final Region left = veil();
    private final Region right = veil();
    private final Region highlight = new Region();
    private final Label title = new Label();
    private final Label description = new Label();
    private final Label progress = new Label();
    private final Button back = new Button(text("back", "Back"));
    private final Button next = new Button(text("next", "Next"));
    private final Button skip = new Button(text("skip", "Skip"));
    private final VBox body = new VBox(10);
    private final VBox card;
    private final String nextText = text("next", "Next");
    private final String finishText = text("finish", "Finish");
    private final String progressPattern = text("progress", "{0} of {1}");
    private Node observedTarget;
    private final InvalidationListener targetChanged = observable -> requestLayout();
    private final InvalidationListener ancestryChanged = observable -> {
        observeTarget(observedTarget);
        requestLayout();
    };
    private final WeakInvalidationListener weakTargetChanged = new WeakInvalidationListener(targetChanged);
    private final WeakInvalidationListener weakAncestryChanged = new WeakInvalidationListener(ancestryChanged);
    private final List<Node> observedNodes = new ArrayList<>();
    private final EventHandler<KeyEvent> keyFilter = this::handleKey;
    private Node focusBefore;
    private Runnable onFinished;
    private int index;

    /** Creates an initially hidden introduction overlay. */
    public IntroductionOverlay() {
        getStyleClass().add("introduction-overlay");
        AccessibilityUtil.setRole(this, AccessibleRole.PARENT,
                text("accessible.role-description", "guided introduction"));
        AccessibilityUtil.bindAccessibleText(this, progress.textProperty());
        setVisible(false);
        setPickOnBounds(true);
        highlight.setManaged(false);
        highlight.setMouseTransparent(true);
        highlight.getStyleClass().add("introduction-highlight");
        title.getStyleClass().add("introduction-title");
        description.getStyleClass().add("introduction-description");
        description.setWrapText(true);
        progress.getStyleClass().add("introduction-progress");
        back.setId("introduction-back");
        next.setId("introduction-next");
        skip.setId("introduction-skip");
        back.setOnAction(event -> showStep(index - 1));
        next.setOnAction(event -> {
            if (index + 1 == activeSteps.size()) {
                dismiss();
            } else {
                showStep(index + 1);
            }
        });
        skip.setOnAction(event -> dismiss());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox actions = new HBox(8, skip, spacer, back, next);
        actions.setAlignment(Pos.CENTER_LEFT);
        card = new VBox(10, progress, body, actions);
        card.getStyleClass().add("introduction-card");
        card.setManaged(false);
        getChildren().addAll(top, bottom, left, right, highlight, card);
        sceneProperty().addListener((observable, oldScene, newScene) -> {
            if (oldScene != null) {
                oldScene.removeEventFilter(KeyEvent.ANY, keyFilter);
            }
            if (newScene == null) {
                observeTarget(null);
            }
            if (newScene != null && isVisible()) {
                newScene.addEventFilter(KeyEvent.ANY, keyFilter);
            }
            requestLayout();
        });
    }

    @Override
    public String getUserAgentStylesheet() {
        return Objects.requireNonNull(IntroductionOverlay.class.getResource("introduction-overlay.css")).toExternalForm();
    }

    /**
     * Returns the steps used for the next run. Changes during a run take
     * effect the next time it starts.
     *
     * @return the modifiable step list
     */
    public final ObservableList<Step> getSteps() {
        return steps;
    }

    /**
     * Sets the callback invoked when the tour is finished or dismissed.
     *
     * @param onFinished callback, or null
     */
    public final void setOnFinished(Runnable onFinished) {
        this.onFinished = onFinished;
    }

    /** Starts the tour from the first step; does nothing when there are no steps. */
    public final void start() {
        if (isVisible() || steps.isEmpty()) {
            return;
        }
        activeSteps = List.copyOf(steps);
        Scene scene = getScene();
        focusBefore = scene == null ? null : scene.getFocusOwner();
        setVisible(true);
        if (scene != null) {
            scene.addEventFilter(KeyEvent.ANY, keyFilter);
        }
        showStep(0);
        next.requestFocus();
    }

    /** Dismisses the active tour and invokes its completion callback once. */
    public final void dismiss() {
        if (!isVisible()) {
            return;
        }
        setVisible(false);
        Scene scene = getScene();
        if (scene != null) {
            scene.removeEventFilter(KeyEvent.ANY, keyFilter);
        }
        observeTarget(null);
        body.getChildren().clear();
        activeSteps = List.of();
        Node previous = focusBefore;
        focusBefore = null;
        if (previous != null && previous.getScene() == scene) {
            previous.requestFocus();
        }
        if (onFinished != null) {
            onFinished.run();
        }
    }

    private void showStep(int stepIndex) {
        index = stepIndex;
        Step step = activeSteps.get(index);
        body.getChildren().clear();
        if (step.content == null) {
            title.setText(step.title);
            description.setText(step.description);
            body.getChildren().addAll(title, description);
        } else {
            body.getChildren().add(step.content);
        }
        progress.setText(MessageFormat.format(progressPattern, index + 1, activeSteps.size()));
        back.setDisable(index == 0);
        next.setText(index + 1 == activeSteps.size() ? finishText : nextText);
        observeTarget(step.target.get());
        requestLayout();
    }

    private void observeTarget(Node target) {
        if (observedTarget != null) {
            observedTarget.boundsInLocalProperty().removeListener(weakTargetChanged);
            observedTarget.localToSceneTransformProperty().removeListener(weakTargetChanged);
            observedTarget.sceneProperty().removeListener(weakTargetChanged);
        }
        for (Node node : observedNodes) {
            node.visibleProperty().removeListener(weakTargetChanged);
            node.parentProperty().removeListener(weakAncestryChanged);
        }
        observedNodes.clear();
        observedTarget = target;
        if (target != null) {
            target.boundsInLocalProperty().addListener(weakTargetChanged);
            target.localToSceneTransformProperty().addListener(weakTargetChanged);
            target.sceneProperty().addListener(weakTargetChanged);
            for (Node node = target; node != null; node = node.getParent()) {
                observedNodes.add(node);
                node.visibleProperty().addListener(weakTargetChanged);
                node.parentProperty().addListener(weakAncestryChanged);
            }
        }
    }

    private void handleKey(KeyEvent event) {
        if (!isVisible()) {
            return;
        }
        if (event.getEventType() == KeyEvent.KEY_PRESSED && event.getCode() == KeyCode.ESCAPE) {
            dismiss();
            event.consume();
        } else if (event.getEventType() == KeyEvent.KEY_PRESSED && event.getCode() == KeyCode.TAB) {
            List<Node> focusable = new ArrayList<>();
            collectFocusable(card, focusable);
            if (!focusable.isEmpty()) {
                int current = focusable.indexOf(getScene().getFocusOwner());
                int nextIndex = current < 0 ? (event.isShiftDown() ? focusable.size() - 1 : 0)
                        : Math.floorMod(current + (event.isShiftDown() ? -1 : 1), focusable.size());
                focusable.get(nextIndex).requestFocus();
            }
            event.consume();
        } else if (!(event.getTarget() instanceof Node) || !isDescendant((Node) event.getTarget())) {
            event.consume();
        }
    }

    private void collectFocusable(Node node, List<Node> result) {
        if (!node.isVisible() || node.isDisabled()) {
            return;
        }
        if (node.isFocusTraversable()) {
            result.add(node);
        }
        if (node instanceof Parent) {
            for (Node child : ((Parent) node).getChildrenUnmodifiable()) {
                collectFocusable(child, result);
            }
        }
    }

    private boolean isDescendant(Node node) {
        for (Node current = node; current != null; current = current.getParent()) {
            if (current == this) {
                return true;
            }
        }
        return false;
    }

    private static String text(String key, String fallback) {
        return BundleType.INTRODUCTION_OVERLAY.getString(key, fallback);
    }

    private static Region veil() {
        Region region = new Region();
        region.setManaged(false);
        region.getStyleClass().add("introduction-veil");
        return region;
    }

    @Override
    protected void layoutChildren() {
        if (activeSteps.isEmpty()) {
            return;
        }
        Node target = activeSteps.get(index).target.get();
        if (target != observedTarget) {
            observeTarget(target);
        }
        double width = getWidth();
        double height = getHeight();
        Bounds bounds = null;
        if (target != null && getScene() != null && target.getScene() == getScene()) {
            boolean visible = true;
            for (Node node = target; node != null; node = node.getParent()) {
                visible &= node.isVisible();
            }
            if (visible) {
                bounds = sceneToLocal(target.localToScene(target.getBoundsInLocal()));
            }
        }
        double x = bounds == null ? 0 : Math.max(0, Math.min(width, bounds.getMinX() - 3));
        double y = bounds == null ? 0 : Math.max(0, Math.min(height, bounds.getMinY() - 3));
        double endX = bounds == null ? 0 : Math.max(x, Math.min(width, bounds.getMaxX() + 3));
        double endY = bounds == null ? 0 : Math.max(y, Math.min(height, bounds.getMaxY() + 3));
        boolean hasTarget = endX > x && endY > y;
        top.resizeRelocate(0, 0, width, hasTarget ? y : height);
        bottom.resizeRelocate(0, endY, width, hasTarget ? height - endY : 0);
        left.resizeRelocate(0, y, hasTarget ? x : 0, endY - y);
        right.resizeRelocate(endX, y, hasTarget ? width - endX : 0, endY - y);
        highlight.setVisible(hasTarget);
        highlight.resizeRelocate(x, y, endX - x, endY - y);
        double cardWidth = Math.min(320, Math.max(0, width - 32));
        double cardHeight = card.prefHeight(cardWidth);
        double cardX = hasTarget ? (endX + 16 + cardWidth <= width ? endX + 16 : x - cardWidth - 16)
                : (width - cardWidth) / 2;
        if (cardX < 16) {
            cardX = (width - cardWidth) / 2;
        }
        double cardY = hasTarget ? y : (height - cardHeight) / 2;
        cardX = Math.max(0, Math.min(width - cardWidth, cardX));
        cardY = Math.max(0, Math.min(height - cardHeight, cardY));
        card.resizeRelocate(cardX, cardY, cardWidth, cardHeight);
    }
}
