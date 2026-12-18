package com.dlsc.gemsfx.skins;

import com.dlsc.gemsfx.GlassPane;
import com.dlsc.gemsfx.docking.Dockable;
import com.dlsc.gemsfx.docking.DockingFloatingGroup;
import com.dlsc.gemsfx.docking.DockingLayoutNode;
import com.dlsc.gemsfx.docking.DockingPane;
import com.dlsc.gemsfx.docking.DockingPosition;
import com.dlsc.gemsfx.docking.model.DockingTree;
import com.dlsc.gemsfx.docking.model.DockingSizing;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javafx.beans.value.ChangeListener;
import javafx.css.PseudoClass;
import javafx.event.EventHandler;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Label;
import javafx.scene.control.SkinBase;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DataFormat;
import javafx.scene.input.DragEvent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.Region;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Rectangle;
import javafx.scene.control.SplitPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.robot.Robot;
import javafx.scene.transform.Transform;
import javafx.stage.Window;

/**
 * Skin of {@link DockingPane}. Structural changes rebuild the rendered scene graph from the current
 * {@link DockingLayoutNode} snapshot; selection-only changes update existing tab groups in place.
 */
public class DockingPaneSkin extends SkinBase<DockingPane> {

    private static final DataFormat DOCKABLE_ID_FORMAT = new DataFormat("application/x-gemsfx-dockable-id");
    private static final DataFormat TAB_GROUP_FORMAT = new DataFormat("application/x-gemsfx-dockable-tab-group");
    private static final PseudoClass ACTIVE = PseudoClass.getPseudoClass("active");
    private static final List<String> DROP_ZONE_STYLES = List.of(
            "drop-zone-center", "drop-zone-left", "drop-zone-right", "drop-zone-top", "drop-zone-bottom");

    private boolean syncingDivider;
    private DockingTree.ResolvedDropTarget previewTarget;
    private final StackPane host = new StackPane();
    private final List<DockingFloatingFrame> floatingFrames = new ArrayList<>();
    private final Pane floatingLayer = new Pane() {
        @Override
        protected void layoutChildren() {
            for (DockingFloatingFrame frame : floatingFrames) {
                frame.layoutIn(getWidth(), getHeight());
            }
        }
    };
    private final StackPane emptyPane = new StackPane();
    private final List<StackPane> contentHosts = new ArrayList<>();
    private final List<Label> graphicLabels = new ArrayList<>();
    private final List<DockingTabPane> tabGroups = new ArrayList<>();
    private DockingTabPane maximizedGroup;
    private Scene focusScene;
    private boolean synchronizingFocus;
    private final Region dropLeafPreview = previewRegion("docking-drop-leaf-preview");
    private final Region dropZonePreview = previewRegion("docking-drop-zone-preview");
    private final Region tabInsertionPreview = previewRegion("docking-tab-insertion-preview");
    private final Map<DockingPosition, StackPane> paneEdgeTargets = new EnumMap<>(DockingPosition.class);
    // Eagerly validate snapshots even when divider synchronization skips rebuilding.
    private final ChangeListener<DockingLayoutNode> layoutListener = (obs, oldLayout, newLayout) -> {
        if (!syncingDivider && !updateSelection(oldLayout, newLayout)) {
            rebuild();
        }
    };
    private final ChangeListener<Node> placeholderListener = (obs, oldPlaceholder, newPlaceholder) -> {
        if (getSkinnable().getLayoutRoot() instanceof DockingLayoutNode.Empty) {
            rebuild();
        }
    };
    private final ChangeListener<Dockable> maximizedListener = (obs, previous, current) -> {
        if (current != null) {
            clearDropPreview();
            hidePaneEdgeTargets();
        }
        if (previous == null || current == null || maximizedGroup == null
                || !maximizedGroup.containsDockable(previous.getId())
                || !maximizedGroup.containsDockable(current.getId())) {
            rebuild();
        }
    };
    private final EventHandler<DragEvent> dragOverHandler = this::handleDragOver;
    private final EventHandler<DragEvent> dragDroppedHandler = this::handleDragDropped;
    private final EventHandler<DragEvent> dragExitedHandler = event -> {
        clearDropPreview();
        hidePaneEdgeTargets();
    };
    private final EventHandler<DragEvent> sceneDragOverHandler = this::handleSceneDragOver;
    private final EventHandler<DragEvent> sceneDragDroppedHandler = this::handleSceneDragDropped;
    private final EventHandler<KeyEvent> keyPressedHandler = this::handleKeyPressed;
    private String activeDragDockableId;
    private boolean dragWholeGroup;
    private boolean dragCancelledByEscape;
    private boolean unsuccessfulDropObserved;
    private Point2D outsideContextDropPosition;
    private Scene activeDragScene;


    /**
     * Creates a skin for the specified docking pane.
     *
     * @param pane the pane to render
     */
    public DockingPaneSkin(DockingPane pane) {
        super(pane);
        emptyPane.getStyleClass().add("docking-empty");
        floatingLayer.getStyleClass().add("docking-floating-layer");
        floatingLayer.setPickOnBounds(false);
        floatingLayer.setMinSize(0, 0);
        Rectangle floatingClip = new Rectangle();
        floatingClip.widthProperty().bind(floatingLayer.widthProperty());
        floatingClip.heightProperty().bind(floatingLayer.heightProperty());
        floatingLayer.setClip(floatingClip);
        for (DockingPosition edge : List.of(DockingPosition.LEFT, DockingPosition.RIGHT,
                DockingPosition.TOP, DockingPosition.BOTTOM)) {
            Region icon = new Region();
            icon.getStyleClass().add("icon");
            StackPane target = new StackPane(icon);
            target.getStyleClass().addAll("docking-pane-edge-target", "pane-edge-" + edge.name().toLowerCase(java.util.Locale.ROOT));
            target.setManaged(false);
            target.setMouseTransparent(true);
            target.setVisible(false);
            paneEdgeTargets.put(edge, target);
        }
        pane.layoutRootProperty().addListener(layoutListener);
        pane.placeholderProperty().addListener(placeholderListener);
        pane.addEventFilter(DragEvent.DRAG_OVER, dragOverHandler);
        pane.addEventFilter(DragEvent.DRAG_DROPPED, dragDroppedHandler);
        pane.addEventFilter(DragEvent.DRAG_EXITED, dragExitedHandler);
        pane.addEventFilter(KeyEvent.KEY_PRESSED, keyPressedHandler);
        registerChangeListener(pane.activeDockableProperty(), obs -> {
            updateActiveGroup();
            focusActiveDockable();
        });
        registerChangeListener(pane.getDockingContext().tabFactoryProperty(), obs -> rebuild());
        registerChangeListener(pane.getDockingContext().tabPaneHeaderFactoryProperty(), obs -> rebuild());
        registerChangeListener(pane.getDockingContext().tabAreaDropEnabledProperty(), obs -> {
            clearDropPreview();
            hidePaneEdgeTargets();
        });
        registerChangeListener(pane.floatingGroupsProperty(), obs -> updateFloatingGroups());
        pane.maximizedDockableProperty().addListener(maximizedListener);
        registerChangeListener(pane.sceneProperty(), obs -> observeFocusScene(pane.getScene()));
        observeFocusScene(pane.getScene());
        rebuild();
    }

    /**
     * Moves focus-owner observation to the pane's current scene, detaching from the old scene
     * before synchronizing with the new one. Passing {@code null} stops observation.
     *
     * @param scene the scene to observe, or {@code null}
     */
    private void observeFocusScene(Scene scene) {
        if (focusScene != null) {
            unregisterChangeListeners(focusScene.focusOwnerProperty());
        }
        focusScene = scene;
        if (scene != null) {
            registerChangeListener(scene.focusOwnerProperty(), obs -> activateFocusedDockable());
            activateFocusedDockable();
        }
    }

    /**
     * Selects the dockable containing the scene's focus owner. The synchronization guard prevents
     * the resulting active-dockable notification from moving focus a second time.
     */
    private void activateFocusedDockable() {
        if (synchronizingFocus || focusScene == null) {
            return;
        }
        Dockable focused = dockableContaining(focusScene.getFocusOwner());
        if (focused != null && focused != getSkinnable().getActiveDockable()) {
            synchronizingFocus = true;
            try {
                getSkinnable().selectDockable(focused.getId());
            } finally {
                synchronizingFocus = false;
            }
        }
    }

    /**
     * Walks the focus owner's ancestors to find a dockable's content or title in this pane.
     * Matching the actual nodes also allows focus inside nested controls and custom tab titles.
     *
     * @param node the node to locate, or {@code null}
     * @return the containing dockable, or {@code null} if none matches
     */
    private Dockable dockableContaining(Node node) {
        DockingPane pane = getSkinnable();
        for (Node ancestor = node; ancestor != null && ancestor != pane; ancestor = ancestor.getParent()) {
            for (Dockable dockable : pane.getDockables()) {
                if (ancestor == dockable.getContent()) {
                    return dockable;
                }
                for (DockingTabPane group : tabGroups) {
                    if (ancestor == group.titleOf(dockable.getId())) {
                        return dockable;
                    }
                }
            }
        }
        return null;
    }

    /**
     * Moves focus to the newly active dockable unless it already holds the focus. The first
     * focusable node of its content is preferred, with the tab title as a fallback. CSS is applied
     * when a rebuild has not yet attached the new content, and the guard prevents focus changes
     * from recursively changing the active dockable.
     */
    private void focusActiveDockable() {
        if (synchronizingFocus || focusScene == null) {
            return;
        }
        Dockable active = getSkinnable().getActiveDockable();
        Dockable focused = dockableContaining(focusScene.getFocusOwner());
        if (active == null || focused == active) {
            return;
        }
        synchronizingFocus = true;
        try {
            if (active.getContent().getScene() != focusScene) {
                getSkinnable().applyCss();
            }
            if (!requestFocusIn(active.getContent())) {
                for (DockingTabPane group : tabGroups) {
                    Node title = group.titleOf(active.getId());
                    if (title != null) {
                        title.requestFocus();
                        break;
                    }
                }
            }
        } finally {
            synchronizingFocus = false;
        }
    }

    /**
     * Searches visible, enabled content depth-first for a focus-traversable node that accepts
     * focus, skipping entire hidden or disabled subtrees.
     *
     * @param node the root of the content subtree
     * @return {@code true} if a node in the subtree became the scene's focus owner
     */
    private boolean requestFocusIn(Node node) {
        if (!node.isVisible() || node.isDisabled()) {
            return false;
        }
        if (node.isFocusTraversable()) {
            node.requestFocus();
            if (focusScene.getFocusOwner() == node) {
                return true;
            }
        }
        if (node instanceof Parent) {
            for (Node child : ((Parent) node).getChildrenUnmodifiable()) {
                if (requestFocusIn(child)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void updateActiveGroup() {
        Dockable dockable = getSkinnable().getActiveDockable();
        for (DockingTabPane group : tabGroups) {
            group.pseudoClassStateChanged(ACTIVE, dockable != null && group.containsDockable(dockable.getId()));
        }
    }

    /**
     * Applies selection-only snapshot changes to existing tab groups without rebuilding the scene
     * graph. This avoids unnecessarily detaching content and disturbing focus when switching tabs.
     * Returns {@code false} when structural or divider changes require a full rebuild instead.
     */
    private boolean updateSelection(DockingLayoutNode oldLayout, DockingLayoutNode newLayout) {
        List<String> selectedIds = new ArrayList<>();
        if (!collectSelectionOnlyChanges(oldLayout, newLayout, selectedIds)) {
            return false;
        }
        for (int i = 0; i < selectedIds.size(); i++) {
            tabGroups.get(i).updateSelection(selectedIds.get(i));
        }
        updateActiveGroup();
        return true;
    }

    /**
     * Compares two snapshots while ignoring selected-tab IDs, collecting the new selections in the
     * same depth-first order used to render tab groups. Collected IDs are usable only if the entire
     * comparison succeeds; a mismatch may leave a partially populated list.
     */
    private static boolean collectSelectionOnlyChanges(DockingLayoutNode oldLayout, DockingLayoutNode newLayout,
                                                       List<String> selectedIds) {
        if (oldLayout instanceof DockingLayoutNode.Tabs && newLayout instanceof DockingLayoutNode.Tabs) {
            DockingLayoutNode.Tabs oldTabs = (DockingLayoutNode.Tabs) oldLayout;
            DockingLayoutNode.Tabs newTabs = (DockingLayoutNode.Tabs) newLayout;
            if (!oldTabs.getDockableIds().equals(newTabs.getDockableIds())) {
                return false;
            }
            selectedIds.add(newTabs.getSelectedId());
            return true;
        }
        if (oldLayout instanceof DockingLayoutNode.Split && newLayout instanceof DockingLayoutNode.Split) {
            DockingLayoutNode.Split oldSplit = (DockingLayoutNode.Split) oldLayout;
            DockingLayoutNode.Split newSplit = (DockingLayoutNode.Split) newLayout;
            if (oldSplit.getOrientation() != newSplit.getOrientation()
                    || !oldSplit.getDividerPositions().equals(newSplit.getDividerPositions())
                    || oldSplit.getChildren().size() != newSplit.getChildren().size()) {
                return false;
            }
            for (int i = 0; i < oldSplit.getChildren().size(); i++) {
                if (!collectSelectionOnlyChanges(oldSplit.getChildren().get(i),
                        newSplit.getChildren().get(i), selectedIds)) {
                    return false;
                }
            }
            return true;
        }
        return oldLayout instanceof DockingLayoutNode.Empty && newLayout instanceof DockingLayoutNode.Empty;
    }

    /**
     * Recreates the rendered split/tab hierarchy after layout structure or tab presentation changes.
     * Existing content and graphics are released before rendering so their nodes can be reused, and
     * keyboard focus on a tab title is restored by dockable ID rather than by obsolete node identity,
     * while focus inside dockable content is restored to the original node when it remains available.
     * Applying CSS attaches newly created split contents before focus is requested.
     */
    private void rebuild() {
        DockingPane pane = getSkinnable();
        String focusedId = focusedDockableId();
        Node focusedContent = null;
        if (focusedId == null && focusScene != null) {
            Node focusOwner = focusScene.getFocusOwner();
            Dockable dockable = dockableContaining(focusOwner);
            if (dockable != null) {
                for (Node node = focusOwner; node != null && node != pane; node = node.getParent()) {
                    if (node == dockable.getContent()) {
                        focusedContent = focusOwner;
                        break;
                    }
                }
            }
        }
        detachContents();
        emptyPane.getChildren().clear();
        maximizedGroup = null;
        Node root = render(pane.getLayoutRoot(), new ArrayList<>());
        root.setDisable(maximizedGroup != null);
        host.getChildren().setAll(root);
        if (maximizedGroup != null) {
            GlassPane glass = new GlassPane();
            glass.setHide(false);
            StackPane overlay = new StackPane(maximizedGroup);
            overlay.getStyleClass().add("docking-maximized-overlay");
            host.getChildren().addAll(glass, overlay);
        }
        floatingFrames.clear();
        floatingLayer.getChildren().clear();
        for (DockingFloatingGroup group : pane.getFloatingGroups()) {
            DockingTabPane tabs = createTabs(group.getTabs(), false);
            DockingFloatingFrame frame = new DockingFloatingFrame(pane, tabs, group);
            floatingFrames.add(frame);
            floatingLayer.getChildren().add(frame);
        }
        host.getChildren().add(floatingLayer);
        host.getChildren().addAll(dropLeafPreview, dropZonePreview, tabInsertionPreview);
        host.getChildren().addAll(paneEdgeTargets.values());
        getChildren().setAll(host);
        clearDropPreview();
        if ((focusedId != null || focusedContent != null) && pane.getSkin() == this) {
            pane.applyCss();
        }
        if (focusedId != null) {
            for (DockingTabPane group : tabGroups) {
                Node title = group.titleOf(focusedId);
                if (title != null) {
                    title.requestFocus();
                    break;
                }
            }
        } else if (focusedContent != null && focusScene != null && focusedContent.getScene() == focusScene
                && !focusedContent.isDisabled()
                && (focusScene.getFocusOwner() == focusedContent || focusScene.getFocusOwner() == null)) {
            focusedContent.requestFocus();
        }
        updateActiveGroup();
    }

    private void updateFloatingGroups() {
        List<DockingFloatingFrame> ordered = new ArrayList<>();
        for (DockingFloatingGroup group : getSkinnable().getFloatingGroups()) {
            DockingFloatingFrame existing = null;
            for (DockingFloatingFrame frame : floatingFrames) {
                if (frame.getGroup().getTabs().getDockableIds().equals(group.getTabs().getDockableIds())) {
                    existing = frame;
                    break;
                }
            }
            if (existing == null) {
                rebuild();
                return;
            }
            existing.update(group);
            ordered.add(existing);
        }
        if (ordered.size() != floatingFrames.size()) {
            rebuild();
            return;
        }
        floatingFrames.clear();
        floatingFrames.addAll(ordered);
        if (!floatingLayer.getChildren().equals(ordered)) {
            floatingLayer.getChildren().setAll(ordered);
        }
        floatingLayer.requestLayout();
        updateActiveGroup();
    }

    @Override
    protected void layoutChildren(double contentX, double contentY, double contentWidth, double contentHeight) {
        host.resizeRelocate(contentX, contentY, contentWidth, contentHeight);
        double size = Math.min(36, Math.min(contentWidth, contentHeight) / 3);
        double inset = Math.min(12, size / 3);
        for (Map.Entry<DockingPosition, StackPane> entry : paneEdgeTargets.entrySet()) {
            double x = (contentWidth - size) / 2;
            double y = (contentHeight - size) / 2;
            switch (entry.getKey()) {
                case LEFT:
                    x = inset;
                    break;
                case RIGHT:
                    x = contentWidth - inset - size;
                    break;
                case TOP:
                    y = inset;
                    break;
                case BOTTOM:
                    y = contentHeight - inset - size;
                    break;
                default:
                    break;
            }
            entry.getValue().resizeRelocate(x, y, size, size);
        }
    }

    /**
     * Releases content nodes and graphic bindings before rebuilding or disposing the skin. Explicit
     * host/label lists are needed because items of an unskinned {@link SplitPane} are not reachable
     * through scene-graph lookup, yet must still release their nodes before those nodes are reused.
     */
    private void detachContents() {
        for (Label label : graphicLabels) {
            label.graphicProperty().unbind();
            label.setGraphic(null);
        }
        graphicLabels.clear();
        tabGroups.clear();
        for (StackPane content : contentHosts) {
            content.getChildren().clear();
        }
        contentHosts.clear();
    }

    /**
     * Finds the dockable ID of a focused title belonging to this pane. Titles are matched by node
     * identity rather than ID alone so a nested docking pane cannot be mistaken for this pane.
     *
     * @return the focused title's dockable ID, or {@code null} if focus is not in one of its titles
     */
    private String focusedDockableId() {
        if (focusScene == null) {
            return null;
        }
        DockingPane pane = getSkinnable();
        for (Node node = focusScene.getFocusOwner(); node != null && node != pane; node = node.getParent()) {
            for (Dockable dockable : pane.getDockables()) {
                for (DockingTabPane group : tabGroups) {
                    if (node == group.titleOf(dockable.getId())) {
                        return dockable.getId();
                    }
                }
            }
        }
        return null;
    }

    /**
     * Builds controls from a layout subtree while recording reusable content/graphic hosts for
     * later cleanup. Each split retains its child-index path into the model so divider changes update
     * the corresponding split rather than another split with the same orientation.
     */
    private Node render(DockingLayoutNode node, List<Integer> path) {
        if (node instanceof DockingLayoutNode.Tabs) {
            DockingTabPane tabs = createTabs((DockingLayoutNode.Tabs) node, true);
            Dockable maximized = getSkinnable().getMaximizedDockable();
            if (maximized != null && tabs.containsDockable(maximized.getId())) {
                maximizedGroup = tabs;
                return new Region();
            }
            return tabs;
        }
        if (node instanceof DockingLayoutNode.Split) {
            DockingLayoutNode.Split split = (DockingLayoutNode.Split) node;
            SplitPane splitPane = new SplitPane();
            splitPane.getStyleClass().add("docking-split");
            splitPane.setOrientation(split.getOrientation());
            for (int i = 0; i < split.getChildren().size(); i++) {
                splitPane.getItems().add(render(split.getChildren().get(i), child(path, i)));
            }
            splitPane.setDividerPositions(split.getDividerPositions().stream().mapToDouble(Double::doubleValue).toArray());
            for (SplitPane.Divider divider : splitPane.getDividers()) {
                divider.positionProperty().addListener((obs, old, value) -> syncDividers(splitPane, path));
            }
            return splitPane;
        }
        Node placeholder = getSkinnable().getPlaceholder();
        if (placeholder != null) {
            emptyPane.getChildren().setAll(placeholder);
        }
        return emptyPane;
    }

    private DockingTabPane createTabs(DockingLayoutNode.Tabs node, boolean draggable) {
        DockingTabPane tabs = new DockingTabPane(getSkinnable(), node);
        tabGroups.add(tabs);
        contentHosts.add((StackPane) tabs.lookup(".docking-tab-content"));
        for (Node label : tabs.lookupAll(".docking-tab-title")) {
            if (label instanceof Label) {
                graphicLabels.add((Label) label);
            }
        }
        if (draggable) {
            installTitleDragHandlers(tabs);
        }
        return tabs;
    }

    private static List<Integer> child(List<Integer> path, int index) {
        List<Integer> child = new ArrayList<>(path);
        child.add(index);
        return child;
    }

    /**
     * Publishes the split's complete, valid divider vector to the model as dividers move. Invalid
     * intermediate vectors and unchanged positions are ignored. The synchronization guard prevents
     * the resulting snapshot notification from rebuilding the split currently being dragged.
     */
    private void syncDividers(SplitPane pane, List<Integer> path) {
        if (syncingDivider) {
            return;
        }
        List<Double> positions = new ArrayList<>();
        double previous = 0;
        for (double position : pane.getDividerPositions()) {
            if (!(position >= previous && position <= 1)) {
                return;
            }
            positions.add(position);
            previous = position;
        }
        DockingLayoutNode node = getSkinnable().getLayoutRoot();
        for (int index : path) {
            node = ((DockingLayoutNode.Split) node).getChildren().get(index);
        }
        if (positions.equals(((DockingLayoutNode.Split) node).getDividerPositions())) {
            return;
        }
        syncingDivider = true;
        try {
            getSkinnable().updateDividerPositions(path, positions);
        } finally {
            syncingDivider = false;
        }
    }

    @Override
    public void dispose() {
        observeFocusScene(null);
        clearDropPreview();
        hidePaneEdgeTargets();
        uninstallSceneDragHandlers();
        DockingPane pane = getSkinnable();
        pane.removeEventFilter(DragEvent.DRAG_OVER, dragOverHandler);
        pane.removeEventFilter(DragEvent.DRAG_DROPPED, dragDroppedHandler);
        pane.removeEventFilter(DragEvent.DRAG_EXITED, dragExitedHandler);
        pane.removeEventFilter(KeyEvent.KEY_PRESSED, keyPressedHandler);
        getSkinnable().layoutRootProperty().removeListener(layoutListener);
        pane.placeholderProperty().removeListener(placeholderListener);
        pane.maximizedDockableProperty().removeListener(maximizedListener);
        detachContents();
        emptyPane.getChildren().clear();
        super.dispose();
    }

    /**
     * Connects tab titles to the drag lifecycle, capturing Shift at gesture start to distinguish
     * whole-group moves from single-tab moves. The group marker is also kept on the source title
     * until drag completion, allowing event handling to identify the gesture without a dragboard.
     */
    private void installTitleDragHandlers(Node root) {
        for (Node title : root.lookupAll(".docking-tab")) {
            if (dockableId(title) == null) {
                continue;
            }
            title.addEventHandler(MouseEvent.DRAG_DETECTED, event -> {
                String id = dockableId(title);
                if (id == null || !getSkinnable().getDockingContext().isDockingEnabled()
                        || getSkinnable().getMaximizedDockable() != null) {
                    return;
                }
                dragWholeGroup = event.isShiftDown();
                title.getProperties().put(TAB_GROUP_FORMAT, dragWholeGroup);
                if (!startDockableDrag(title, id)) {
                    dragWholeGroup = false;
                    title.getProperties().remove(TAB_GROUP_FORMAT);
                    return;
                }
                beginDrag(id);
                event.consume();
            });
            title.addEventHandler(DragEvent.DRAG_DONE, event -> {
                try {
                    completeDrag(dockableId(title), event.getTransferMode(), event.getScreenX(), event.getScreenY());
                } finally {
                    title.getProperties().remove(TAB_GROUP_FORMAT);
                }
            });
        }
    }

    /**
     * Starts the JavaFX drag gesture for a dockable title.
     *
     * @param title      the title node that initiated the drag
     * @param dockableId the ID carried by the drag gesture
     * @return {@code true} if the dragboard accepted the dockable ID
     */
    protected boolean startDockableDrag(Node title, String dockableId) {
        Image dragView = createDockableDragView(dockableId);
        Dragboard dragboard = title.startDragAndDrop(TransferMode.MOVE);
        dragboard.setDragView(dragView, dragView.getWidth() / 2, 18);
        ClipboardContent content = new ClipboardContent();
        content.put(DOCKABLE_ID_FORMAT, dockableId);
        if (dragWholeGroup) {
            content.put(TAB_GROUP_FORMAT, true);
        }
        return dragboard.setContent(content);
    }

    /**
     * Builds a themed drag preview from the dockable's title and a scaled content snapshot.
     * A separate scene allows CSS and layout to determine the preview's dimensions.
     *
     * @param dockableId the dockable to preview
     * @return the resulting drag image
     * @throws IllegalArgumentException if the dockable ID is unknown
     */
    private Image createDockableDragView(String dockableId) {
        Dockable dockable = getSkinnable().getDockingContext().getDockables().stream()
                .filter(item -> item.getId().equals(dockableId))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Unknown dockable id: " + dockableId));
        Image content = snapshotDockableContent(dockable.getContent());
        Label title = new Label(dockable.getTitle());
        title.getStyleClass().add("docking-drag-title");
        title.setMnemonicParsing(false);
        title.setMinWidth(0);
        title.setMaxWidth(Double.MAX_VALUE);
        VBox preview = new VBox(title, new ImageView(content));
        preview.getStyleClass().addAll("docking-pane", "docking-drag-preview");
        preview.setPrefWidth(Math.max(180, content.getWidth() + 18));
        configureSnapshotScene(new Scene(preview));
        preview.applyCss();
        preview.autosize();
        preview.layout();
        return snapshot(preview, 320, 240);
    }

    /**
     * Snapshots attached content in place, but temporarily mounts detached content so CSS and layout
     * can provide meaningful dimensions. The temporary parent is removed and the original size and
     * layout coordinates are restored even if snapshot creation fails.
     */
    private Image snapshotDockableContent(Node content) {
        if (content.getParent() != null || content.getScene() != null) {
            return snapshot(content, 280, 180);
        }
        Bounds bounds = content.getLayoutBounds();
        double oldX = content.getLayoutX();
        double oldY = content.getLayoutY();
        double width = bounds.getWidth() > 0 ? bounds.getWidth() : content.prefWidth(-1);
        if (!(width > 0)) {
            width = Math.max(1, getSkinnable().getWidth());
        }
        double height = bounds.getHeight() > 0 ? bounds.getHeight() : content.prefHeight(width);
        if (!(height > 0)) {
            height = Math.max(1, getSkinnable().getHeight());
        }
        StackPane temporaryRoot = new StackPane(content);
        temporaryRoot.getStyleClass().add("docking-pane");
        try {
            configureSnapshotScene(new Scene(temporaryRoot, width, height));
            temporaryRoot.applyCss();
            temporaryRoot.resize(width, height);
            temporaryRoot.layout();
            return snapshot(content, 280, 180);
        } finally {
            temporaryRoot.getChildren().clear();
            content.resize(bounds.getWidth(), bounds.getHeight());
            content.setLayoutX(oldX);
            content.setLayoutY(oldY);
        }
    }

    /**
     * Copies the pane's user-agent stylesheet and the relevant scene, root, and pane stylesheets
     * into a temporary snapshot scene so drag images reflect the current theme.
     *
     * @param scene the temporary snapshot scene
     */
    private void configureSnapshotScene(Scene scene) {
        scene.getStylesheets().add(getSkinnable().getUserAgentStylesheet());
        Scene source = getSkinnable().getScene();
        if (source != null) {
            scene.getStylesheets().addAll(source.getStylesheets());
            scene.getStylesheets().addAll(source.getRoot().getStylesheets());
        }
        scene.getStylesheets().addAll(getSkinnable().getStylesheets());
    }

    /**
     * Produces a transparent drag image that fits the requested limits without enlarging the node.
     * Both the transform and viewport use the same scale, accounting for nonzero bounds origins
     * while keeping the resulting image dimensions within the limits.
     */
    private Image snapshot(Node node, double maxWidth, double maxHeight) {
        Bounds bounds = node.getBoundsInParent();
        double scale = Math.min(1, Math.min(maxWidth / Math.max(1, bounds.getWidth()),
                maxHeight / Math.max(1, bounds.getHeight())));
        SnapshotParameters parameters = new SnapshotParameters();
        parameters.setFill(Color.TRANSPARENT);
        parameters.setTransform(Transform.scale(scale, scale));
        parameters.setViewport(new Rectangle2D(Math.floor(bounds.getMinX() * scale), Math.floor(bounds.getMinY() * scale),
                Math.max(1, Math.min(maxWidth, Math.ceil(bounds.getWidth() * scale))),
                Math.max(1, Math.min(maxHeight, Math.ceil(bounds.getHeight() * scale)))));
        return node.snapshot(parameters, null);
    }

    /**
     * Validates docking gestures and previews their destination without moving dockables. Empty
     * panes and explicit pane-wide edge targets take precedence over individual group targets;
     * single-tab and whole-group gestures use their respective context validation rules.
     * Drags without a dockable ID are routed to the external dockable-creation path.
     */
    private void handleDragOver(DragEvent event) {
        if (isForeignDockingDrag(event)) {
            clearDropPreview();
            hidePaneEdgeTargets();
            return;
        }
        String draggedId = draggedDockableId(event);
        DockingPane pane = getSkinnable();
        if (pane.getMaximizedDockable() != null) {
            clearDropPreview();
            hidePaneEdgeTargets();
            if (draggedId != null) {
                event.consume();
            }
            return;
        }
        if (draggedId == null) {
            if (getSkinnable().getDockingContext().canAcceptDockableDrop(event)) {
                handleExternalDragOver(event);
            } else {
                clearDropPreview();
                hidePaneEdgeTargets();
            }
            return;
        }
        if (!pane.getDockingContext().isDockingEnabled()) {
            clearDropPreview();
            hidePaneEdgeTargets();
            event.consume();
            return;
        }
        if (isOverFloatingFrame(event)) {
            clearDropPreview();
            hidePaneEdgeTargets();
            event.consume();
            return;
        }
        boolean wholeGroup = isTabGroupDrag(event);
        TabDropTarget tabTarget = resolveTabDropTarget(event);
        if (tabTarget != null) {
            hidePaneEdgeTargets();
            if (canDropAtTabIndex(tabTarget, draggedId, wholeGroup)) {
                showTabInsertionPreview(tabTarget);
                event.acceptTransferModes(TransferMode.MOVE);
            } else {
                clearDropPreview();
            }
            event.consume();
            return;
        }
        showPaneEdgeTargets(draggedId, wholeGroup);
        if (pane.getLayoutRoot() instanceof DockingLayoutNode.Empty && isInsidePane(event)
                && (wholeGroup
                ? pane.getDockingContext().canMoveTabGroup(pane, draggedId, null, DockingPosition.CENTER)
                : pane.canMoveDockableToPaneEdge(draggedId, DockingPosition.LEFT))) {
            showEmptyPanePreview();
            event.acceptTransferModes(TransferMode.MOVE);
            event.consume();
            return;
        }
        DockingPosition paneEdge = resolvePaneEdgeTarget(event.getX(), event.getY());
        if (paneEdge != null) {
            showPaneEdgePreview(paneEdge, draggedId, wholeGroup);
            event.acceptTransferModes(TransferMode.MOVE);
            event.consume();
            return;
        }
        DockingTree.ResolvedDropTarget target = resolveDropTarget(event.getX(), event.getY(), intersectedNode(event), draggedId);
        if (target == null || !(wholeGroup
                ? pane.getDockingContext().canMoveTabGroup(pane, draggedId, target.getTargetId(), target.getPosition())
                : pane.canMoveDockable(draggedId, target.getTargetId(), target.getPosition()))) {
            clearDropPreview();
            event.consume();
            return;
        }
        showDropPreview(target, draggedId, wholeGroup);
        event.acceptTransferModes(TransferMode.MOVE);
        event.consume();
    }

    /**
     * Resolves the final destination and commits a single-tab or whole-group move, using the same
     * target precedence as drag-over handling. Failed docking attempts are recorded so drag
     * completion does not mistake a rejected in-pane drop for a request to create a floating window.
     */
    private void handleDragDropped(DragEvent event) {
        if (isForeignDockingDrag(event)) {
            clearDropPreview();
            hidePaneEdgeTargets();
            return;
        }
        String draggedId = draggedDockableId(event);
        DockingPane pane = getSkinnable();
        if (pane.getMaximizedDockable() != null) {
            if (draggedId != null) {
                recordUnsuccessfulDrop(draggedId);
                event.setDropCompleted(false);
                event.consume();
            }
            clearDropPreview();
            hidePaneEdgeTargets();
            return;
        }
        if (draggedId == null) {
            if (getSkinnable().getDockingContext().canAcceptDockableDrop(event)) {
                handleExternalDragDropped(event);
            }
            return;
        }
        if (!pane.getDockingContext().isDockingEnabled()) {
            recordUnsuccessfulDrop(draggedId);
            event.setDropCompleted(false);
            event.consume();
            clearDropPreview();
            hidePaneEdgeTargets();
            return;
        }
        if (isOverFloatingFrame(event)) {
            recordUnsuccessfulDrop(draggedId);
            event.setDropCompleted(false);
            event.consume();
            clearDropPreview();
            hidePaneEdgeTargets();
            return;
        }
        boolean wholeGroup = isTabGroupDrag(event);
        TabDropTarget tabTarget = resolveTabDropTarget(event);
        if (tabTarget != null) {
            boolean moved = wholeGroup
                    ? pane.getDockingContext().moveTabGroupAtTabIndex(pane, draggedId, tabTarget.targetId(), tabTarget.index)
                    : pane.getDockingContext().moveDockableAtTabIndex(pane, draggedId, tabTarget.targetId(), tabTarget.index);
            if (!moved) {
                recordUnsuccessfulDrop(draggedId);
            }
            event.setDropCompleted(moved);
            event.consume();
            clearDropPreview();
            hidePaneEdgeTargets();
            return;
        }
        showPaneEdgeTargets(draggedId, wholeGroup);
        DockingPosition paneEdge = resolvePaneEdgeTarget(event.getX(), event.getY());
        boolean moved;
        if (pane.getLayoutRoot() instanceof DockingLayoutNode.Empty && isInsidePane(event)) {
            moved = wholeGroup
                    ? pane.getDockingContext().moveTabGroup(pane, draggedId, null, DockingPosition.CENTER)
                    : pane.moveDockableToPaneEdge(draggedId, DockingPosition.LEFT);
        } else if (paneEdge != null) {
            moved = wholeGroup ? pane.getDockingContext().moveTabGroup(pane, draggedId, null, paneEdge)
                    : pane.moveDockableToPaneEdge(draggedId, paneEdge);
        } else {
            DockingTree.ResolvedDropTarget target = resolveDropTarget(event.getX(), event.getY(), intersectedNode(event), draggedId);
            moved = target != null && (wholeGroup
                    ? pane.getDockingContext().moveTabGroup(pane, draggedId, target.getTargetId(), target.getPosition())
                    : pane.moveDockable(draggedId, target.getTargetId(), target.getPosition()));
        }
        if (moved) {
            event.setDropCompleted(true);
            event.consume();
        } else {
            recordUnsuccessfulDrop(draggedId);
            event.setDropCompleted(false);
            event.consume();
        }
        clearDropPreview();
        hidePaneEdgeTargets();
    }

    /**
     * Previews a destination for an accepted external drag without invoking the dockable factory.
     * The eventual drop may create content at a pane-wide edge, in an empty pane, or relative to a
     * group; COPY and MOVE are both offered because the external source determines its semantics.
     */
    private void handleExternalDragOver(DragEvent event) {
        DockingPane pane = getSkinnable();
        if (isOverFloatingFrame(event)) {
            clearDropPreview();
            hidePaneEdgeTargets();
            event.consume();
            return;
        }
        TabDropTarget tabTarget = resolveTabDropTarget(event);
        if (tabTarget != null) {
            hidePaneEdgeTargets();
            showTabInsertionPreview(tabTarget);
            event.acceptTransferModes(TransferMode.COPY, TransferMode.MOVE);
            event.consume();
            return;
        }
        showPaneEdgeTargets(null);
        DockingPosition paneEdge = resolvePaneEdgeTarget(event.getX(), event.getY());
        if (paneEdge != null) {
            showPaneEdgePreview(paneEdge, null, false);
        } else if (pane.getLayoutRoot() instanceof DockingLayoutNode.Empty && isInsidePane(event)) {
            showEmptyPanePreview();
        } else {
            DockingTree.ResolvedDropTarget target = resolveDropTarget(event.getX(), event.getY(), intersectedNode(event), null);
            if (target == null) {
                clearDropPreview();
                event.consume();
                return;
            }
            showDropPreview(target, null, false);
        }
        event.acceptTransferModes(TransferMode.COPY, TransferMode.MOVE);
        event.consume();
    }

    /**
     * Delegates dockable creation to the context only after resolving the external drop's final
     * destination. Preview cleanup is unconditional, including when application-supplied drop
     * callbacks fail, so stale indicators do not remain after the gesture ends.
     */
    private void handleExternalDragDropped(DragEvent event) {
        DockingPane pane = getSkinnable();
        try {
            if (isOverFloatingFrame(event)) {
                event.setDropCompleted(false);
                return;
            }
            TabDropTarget tabTarget = resolveTabDropTarget(event);
            if (tabTarget != null) {
                event.setDropCompleted(pane.getDockingContext()
                        .dropDockableAtTabIndex(pane, event, tabTarget.targetId(), tabTarget.index).isPresent());
                return;
            }
            showPaneEdgeTargets(null);
            DockingPosition paneEdge = resolvePaneEdgeTarget(event.getX(), event.getY());
            boolean dropped;
            if (paneEdge != null) {
                dropped = pane.getDockingContext().dropDockable(pane, event, null, paneEdge).isPresent();
            } else if (pane.getLayoutRoot() instanceof DockingLayoutNode.Empty && isInsidePane(event)) {
                dropped = pane.getDockingContext().dropDockable(pane, event, null, DockingPosition.CENTER).isPresent();
            } else {
                DockingTree.ResolvedDropTarget target = resolveDropTarget(event.getX(), event.getY(), intersectedNode(event), null);
                dropped = target != null && pane.getDockingContext()
                        .dropDockable(pane, event, target.getTargetId(), target.getPosition()).isPresent();
            }
            event.setDropCompleted(dropped);
        } finally {
            event.consume();
            clearDropPreview();
            hidePaneEdgeTargets();
        }
    }

    private boolean isOverFloatingFrame(DragEvent event) {
        Point2D point = floatingLayer.sceneToLocal(
                getSkinnable().localToScene(event.getX(), event.getY()));
        for (DockingFloatingFrame frame : floatingFrames) {
            if (frame.getLayoutBounds().contains(frame.parentToLocal(point))) {
                return true;
            }
        }
        return false;
    }

    private TabDropTarget resolveTabDropTarget(DragEvent event) {
        if (!getSkinnable().getDockingContext().isTabAreaDropEnabled()) {
            return null;
        }
        Point2D point = getSkinnable().localToScene(event.getX(), event.getY());
        Node picked = intersectedNode(event);
        for (DockingTabPane tabs : tabGroups) {
            if (picked != null && !tabs.isTabStripNode(picked)) {
                continue;
            }
            int index = tabs.tabGapAt(point);
            if (index >= 0) {
                return new TabDropTarget(tabs, index);
            }
        }
        return null;
    }

    private boolean canDropAtTabIndex(TabDropTarget target, String id, boolean wholeGroup) {
        DockingPane pane = getSkinnable();
        return wholeGroup
                ? pane.getDockingContext().canMoveTabGroup(pane, id, target.targetId(), DockingPosition.CENTER)
                : pane.getDockingContext().canMoveDockableToTabIndex(pane, id, target.targetId(), target.index);
    }

    private void showTabInsertionPreview(TabDropTarget target) {
        clearDropPreview();
        Bounds bounds = host.sceneToLocal(target.tabs.tabGapBounds(target.index));
        double x = target.index == 0 ? bounds.getMinX() : bounds.getMaxX();
        x = Math.max(0, Math.min(x - 1.5, host.getWidth() - 3));
        tabInsertionPreview.resizeRelocate(x, bounds.getMinY(), 3, bounds.getHeight());
        tabInsertionPreview.setVisible(true);
    }

    private static final class TabDropTarget {
        private final DockingTabPane tabs;
        private final int index;

        private TabDropTarget(DockingTabPane tabs, int index) {
            this.tabs = tabs;
            this.index = index;
        }

        private String targetId() {
            return tabs.selectedDockableId();
        }
    }

    private boolean isInsidePane(DragEvent event) {
        DockingPane pane = getSkinnable();
        return event.getX() >= 0 && event.getX() <= pane.getWidth()
                && event.getY() >= 0 && event.getY() <= pane.getHeight();
    }

    private void showPaneEdgeTargets(String draggedId) {
        showPaneEdgeTargets(draggedId, false);
    }

    /**
     * Shows pane-wide edge targets only for split layouts and permitted moves. A {@code null}
     * dragged ID represents an external drag, whose dockable has not yet been created.
     *
     * @param draggedId the internal dockable ID, or {@code null} for an external drag
     * @param wholeGroup whether the internal drag moves the entire tab group
     */
    private void showPaneEdgeTargets(String draggedId, boolean wholeGroup) {
        DockingPane pane = getSkinnable();
        boolean splitLayout = pane.getLayoutRoot() instanceof DockingLayoutNode.Split;
        for (Map.Entry<DockingPosition, StackPane> entry : paneEdgeTargets.entrySet()) {
            entry.getValue().setVisible(splitLayout
                    && (draggedId == null || (wholeGroup
                    ? pane.getDockingContext().canMoveTabGroup(pane, draggedId, null, entry.getKey())
                    : pane.canMoveDockableToPaneEdge(draggedId, entry.getKey()))));
        }
    }

    private void hidePaneEdgeTargets() {
        for (StackPane target : paneEdgeTargets.values()) {
            target.setVisible(false);
            target.pseudoClassStateChanged(ACTIVE, false);
        }
    }

    private DockingPosition resolvePaneEdgeTarget(double x, double y) {
        Point2D point = host.sceneToLocal(getSkinnable().localToScene(x, y));
        for (Map.Entry<DockingPosition, StackPane> entry : paneEdgeTargets.entrySet()) {
            StackPane target = entry.getValue();
            if (target.isVisible() && target.getBoundsInParent().contains(point)) {
                return entry.getKey();
            }
        }
        return null;
    }

    private void showPaneEdgePreview(DockingPosition edge, String draggedId, boolean wholeGroup) {
        clearDropPreview();
        double width = host.getWidth();
        double height = host.getHeight();
        boolean horizontal = edge == DockingPosition.LEFT || edge == DockingPosition.RIGHT;
        double zoneWidth = horizontal ? width / 2 : width;
        double zoneHeight = horizontal ? height : height / 2;
        double x = edge == DockingPosition.RIGHT ? width / 2 : 0;
        double y = edge == DockingPosition.BOTTOM ? height / 2 : 0;
        dropLeafPreview.resizeRelocate(0, 0, width, height);
        dropLeafPreview.setVisible(true);
        dropZonePreview.getStyleClass().add(previewStyle(edge));
        dropZonePreview.resizeRelocate(x, y, zoneWidth, zoneHeight);
        showPreferredPreview(draggedId, wholeGroup, null, edge);
        dropZonePreview.setVisible(true);
        paneEdgeTargets.get(edge).pseudoClassStateChanged(ACTIVE, true);
    }

    private void showEmptyPanePreview() {
        clearDropPreview();
        dropZonePreview.getStyleClass().add(previewStyle(DockingPosition.CENTER));
        dropZonePreview.resizeRelocate(0, 0, host.getWidth(), host.getHeight());
        dropZonePreview.setVisible(true);
    }

    private static String dockableId(Node node) {
        Object value = node.getProperties().get(DockingTabPane.DOCKABLE_ID_KEY);
        return value instanceof String ? (String) value : null;
    }

    /**
     * Resolves an internal dockable ID from the dragboard, falling back to the gesture source when
     * no ID is available on the dragboard.
     *
     * @param event the drag event
     * @return the dragged dockable ID, or {@code null} for an unrecognized drag
     */
    private static String draggedDockableId(DragEvent event) {
        Dragboard dragboard = event.getDragboard();
        if (dragboard != null && dragboard.hasContent(DOCKABLE_ID_FORMAT)) {
            Object value = dragboard.getContent(DOCKABLE_ID_FORMAT);
            return value instanceof String ? (String) value : null;
        }
        Object gestureSource = event.getGestureSource();
        return gestureSource instanceof Node ? dockableId((Node) gestureSource) : null;
    }

    /**
     * Detects docking drags that belong to another docking context. A dockable ID only identifies
     * a dockable within its own context, so such a drag must never be resolved against this pane's
     * context. A docking drag without a gesture source was started by another application.
     *
     * @param event the drag event
     * @return {@code true} if the event carries a dockable of a different context
     */
    private boolean isForeignDockingDrag(DragEvent event) {
        if (draggedDockableId(event) == null) {
            return false;
        }
        Object gestureSource = event.getGestureSource();
        if (!(gestureSource instanceof Node)) {
            return true;
        }
        for (Node node = (Node) gestureSource; node != null; node = node.getParent()) {
            if (node instanceof DockingPane) {
                return ((DockingPane) node).getDockingContext() != getSkinnable().getDockingContext();
            }
        }
        return false;
    }

    /**
     * Checks the whole-group marker on the dragboard or the source node. The source-node marker
     * also identifies the gesture when a dragboard is unavailable.
     *
     * @param event the drag event
     * @return {@code true} if the gesture moves the entire tab group
     */
    private static boolean isTabGroupDrag(DragEvent event) {
        Dragboard dragboard = event.getDragboard();
        if (dragboard != null && Boolean.TRUE.equals(dragboard.getContent(TAB_GROUP_FORMAT))) {
            return true;
        }
        Object source = event.getGestureSource();
        return source instanceof Node && Boolean.TRUE.equals(((Node) source).getProperties().get(TAB_GROUP_FORMAT));
    }

    private DockingTree.ResolvedDropTarget resolveDropTarget(double x, double y, Node intersectedNode, String draggedId) {
        DockingPane pane = getSkinnable();
        return DockingTree.resolveDropTarget(pane.getLayoutRoot(), x, y, pane.getWidth(), pane.getHeight(),
                hoveredDockableId(intersectedNode), draggedId);
    }

    private static Node intersectedNode(DragEvent event) {
        PickResult pickResult = event.getPickResult();
        return pickResult == null ? null : pickResult.getIntersectedNode();
    }

    private static String hoveredDockableId(Node intersectedNode) {
        for (Node node = intersectedNode; node != null; node = node.getParent()) {
            String id = dockableId(node);
            if (id != null) {
                return id;
            }
        }
        return null;
    }

    private void handleKeyPressed(KeyEvent event) {
        if (event.getCode() == KeyCode.ESCAPE && activeDragDockableId != null) {
            dragCancelledByEscape = true;
            clearDropPreview();
            hidePaneEdgeTargets();
        }
    }

    private void beginDrag(String dockableId) {
        activeDragDockableId = dockableId;
        dragCancelledByEscape = false;
        unsuccessfulDropObserved = false;
        outsideContextDropPosition = null;
        showPaneEdgeTargets(dockableId, dragWholeGroup);
        installSceneDragHandlers();
    }

    private void installSceneDragHandlers() {
        uninstallSceneDragHandlers();
        Scene scene = getSkinnable().getScene();
        if (scene == null) {
            return;
        }
        scene.addEventFilter(DragEvent.DRAG_OVER, sceneDragOverHandler);
        scene.addEventFilter(DragEvent.DRAG_DROPPED, sceneDragDroppedHandler);
        activeDragScene = scene;
    }

    private void uninstallSceneDragHandlers() {
        if (activeDragScene == null) {
            return;
        }
        activeDragScene.removeEventFilter(DragEvent.DRAG_OVER, sceneDragOverHandler);
        activeDragScene.removeEventFilter(DragEvent.DRAG_DROPPED, sceneDragDroppedHandler);
        activeDragScene = null;
    }

    private void handleSceneDragOver(DragEvent event) {
        if (!getSkinnable().getDockingContext().isFloatingEnabled()
                || getSkinnable().getMaximizedDockable() != null
                || !isActiveDockableDrag(event) || isInsideContextPane(intersectedNode(event))) {
            return;
        }
        event.acceptTransferModes(TransferMode.MOVE);
        event.consume();
    }

    private void handleSceneDragDropped(DragEvent event) {
        if (!getSkinnable().getDockingContext().isFloatingEnabled()
                || getSkinnable().getMaximizedDockable() != null
                || !isActiveDockableDrag(event) || isInsideContextPane(intersectedNode(event))) {
            return;
        }
        if (handleExternalDrop(activeDragDockableId, event.getScreenX(), event.getScreenY())) {
            event.setDropCompleted(true);
            event.consume();
        }
    }

    private boolean isActiveDockableDrag(DragEvent event) {
        String draggedId = draggedDockableId(event);
        return activeDragDockableId != null && activeDragDockableId.equals(draggedId);
    }

    /**
     * Checks whether a picked node belongs to any docking pane in the same context, including a
     * pane nested within other scene-graph nodes.
     *
     * @param node the picked node, or {@code null}
     * @return {@code true} if an ancestor is a pane belonging to this context
     */
    private boolean isInsideContextPane(Node node) {
        DockingPane contextPane = getSkinnable();
        for (Node current = node; current != null; current = current.getParent()) {
            if (current instanceof DockingPane
                    && ((DockingPane) current).getDockingContext() == contextPane.getDockingContext()) {
                return true;
            }
        }
        return false;
    }

    private boolean handleExternalDrop(String dockableId, double screenX, double screenY) {
        if (dockableId == null || !dockableId.equals(activeDragDockableId) || dragCancelledByEscape) {
            return false;
        }
        outsideContextDropPosition = new Point2D(screenX, screenY);
        return true;
    }

    /**
     * Distinguishes completed or rejected docking and Escape cancellation from outside drops that
     * should float the dragged tab or group. A recorded scene drop outside the context's panes takes
     * precedence over drag-done data; otherwise zero native drag-done coordinates fall back to the
     * mouse position. Without a recorded outside drop, all panes in the context are checked before
     * creating a floating window, and gesture state is cleared even if floating fails.
     */
    private void completeDrag(String dockableId, TransferMode transferMode, double screenX, double screenY) {
        if (!getSkinnable().getDockingContext().isFloatingEnabled()
                || getSkinnable().getMaximizedDockable() != null
                || dockableId == null || !dockableId.equals(activeDragDockableId) || dragCancelledByEscape
                || (outsideContextDropPosition == null && (transferMode != null || unsuccessfulDropObserved))) {
            finishDrag();
            return;
        }
        Point2D dropPosition = outsideContextDropPosition;
        if (dropPosition == null) {
            // Native JavaFX drag-done events can report zero coordinates instead of the drop location.
            dropPosition = screenX == 0 && screenY == 0
                    ? new Robot().getMousePosition() : new Point2D(screenX, screenY);
        }
        try {
            if (outsideContextDropPosition != null || isOutsideAllContextPanes(dropPosition.getX(), dropPosition.getY())) {
                if (dragWholeGroup) {
                    getSkinnable().getDockingContext().floatTabGroup(dockableId, dropPosition.getX(), dropPosition.getY());
                } else {
                    getSkinnable().getDockingContext().floatDockable(dockableId, dropPosition.getX(), dropPosition.getY());
                }
            }
        } finally {
            finishDrag();
        }
    }

    private void recordUnsuccessfulDrop(String dockableId) {
        if (dockableId != null && dockableId.equals(activeDragDockableId)) {
            unsuccessfulDropObserved = true;
        }
    }

    /**
     * Checks screen coordinates against this context's panes across all JavaFX windows, not just
     * the source pane. This prevents an unaccepted drop over another context pane from becoming a
     * floating window. Non-finite coordinates are rejected rather than treated as an outside drop.
     */
    private boolean isOutsideAllContextPanes(double screenX, double screenY) {
        if (!Double.isFinite(screenX) || !Double.isFinite(screenY)) {
            return false;
        }
        for (Window window : Window.getWindows()) {
            Scene scene = window.getScene();
            if (scene == null || scene.getRoot() == null) {
                continue;
            }
            for (DockingPane pane : contextPanes(scene.getRoot(), getSkinnable().getDockingContext())) {
                Bounds bounds = pane.localToScreen(pane.getBoundsInLocal());
                if (bounds != null && bounds.contains(screenX, screenY)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static List<DockingPane> contextPanes(Node node, com.dlsc.gemsfx.docking.DockingContext context) {
        List<DockingPane> panes = new ArrayList<>();
        collectContextPanes(node, context, panes);
        return panes;
    }

    /**
     * Recursively collects panes belonging to the given context, including panes nested inside
     * other panes, for screen-coordinate checks across windows.
     *
     * @param node the root of the subtree to search
     * @param context the context whose panes are wanted
     * @param panes the destination list
     */
    private static void collectContextPanes(Node node, com.dlsc.gemsfx.docking.DockingContext context, List<DockingPane> panes) {
        if (node instanceof DockingPane && ((DockingPane) node).getDockingContext() == context) {
            panes.add((DockingPane) node);
        }
        if (node instanceof Parent) {
            for (Node child : ((Parent) node).getChildrenUnmodifiable()) {
                collectContextPanes(child, context, panes);
            }
        }
    }

    private void resetDragState() {
        activeDragDockableId = null;
        dragWholeGroup = false;
        dragCancelledByEscape = false;
        unsuccessfulDropObserved = false;
        outsideContextDropPosition = null;
    }

    private void finishDrag() {
        resetDragState();
        uninstallSceneDragHandlers();
        clearDropPreview();
        hidePaneEdgeTargets();
    }

    private void showDropPreview(DockingTree.ResolvedDropTarget target, String draggedId, boolean wholeGroup) {
        if (target.equals(previewTarget)) {
            return;
        }
        clearDropPreview();
        dropLeafPreview.resizeRelocate(target.getLeafX(), target.getLeafY(), target.getLeafWidth(), target.getLeafHeight());
        dropLeafPreview.setVisible(true);
        dropZonePreview.getStyleClass().add(previewStyle(target.getPosition()));
        dropZonePreview.resizeRelocate(target.getZoneX(), target.getZoneY(), target.getZoneWidth(), target.getZoneHeight());
        showPreferredPreview(draggedId, wholeGroup, target.getTargetId(), target.getPosition());
        dropZonePreview.setVisible(true);
        previewTarget = target;
    }

    private void showPreferredPreview(String draggedId, boolean wholeGroup, String targetId, DockingPosition position) {
        if (draggedId == null || position == DockingPosition.CENTER) {
            return;
        }
        DockingPane pane = getSkinnable();
        Dockable dockable = pane.getDockingContext().getDockables().stream()
                .filter(item -> item.getId().equals(draggedId)).findFirst().orElse(null);
        if (dockable == null) {
            return;
        }
        List<String> sourceIds = List.of(draggedId);
        if (wholeGroup) {
            DockingPane source = dockable.getDockingPane();
            DockingLayoutNode.Tabs group = findGroup(source.getLayoutRoot(), draggedId);
            if (group == null) {
                group = source.getFloatingGroups().stream().map(DockingFloatingGroup::getTabs)
                        .filter(tabs -> tabs.getDockableIds().contains(draggedId)).findFirst().orElseThrow();
            }
            sourceIds = group.getDockableIds();
            String selectedId = group.getSelectedId();
            dockable = pane.getDockingContext().getDockables().stream()
                    .filter(item -> item.getId().equals(selectedId)).findFirst().orElseThrow();
        }
        if (dockable.getPreferredDockingSize() != null) {
            Rectangle2D bounds = DockingSizing.preview(pane.getLayoutRoot(), sourceIds, dockable,
                    targetId, position, pane.getWidth(), pane.getHeight());
            dropZonePreview.resizeRelocate(bounds.getMinX(), bounds.getMinY(), bounds.getWidth(), bounds.getHeight());
        }
    }

    private static DockingLayoutNode.Tabs findGroup(DockingLayoutNode node, String id) {
        if (node instanceof DockingLayoutNode.Tabs) {
            DockingLayoutNode.Tabs tabs = (DockingLayoutNode.Tabs) node;
            return tabs.getDockableIds().contains(id) ? tabs : null;
        }
        if (node instanceof DockingLayoutNode.Split) {
            for (DockingLayoutNode child : ((DockingLayoutNode.Split) node).getChildren()) {
                DockingLayoutNode.Tabs found = findGroup(child, id);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private void clearDropPreview() {
        tabInsertionPreview.setVisible(false);
        dropLeafPreview.setVisible(false);
        dropZonePreview.setVisible(false);
        dropZonePreview.getStyleClass().removeAll(DROP_ZONE_STYLES);
        for (StackPane target : paneEdgeTargets.values()) {
            target.pseudoClassStateChanged(ACTIVE, false);
        }
        previewTarget = null;
    }

    private static String previewStyle(com.dlsc.gemsfx.docking.DockingPosition position) {
        switch (position) {
            case LEFT:
                return "drop-zone-left";
            case RIGHT:
                return "drop-zone-right";
            case TOP:
                return "drop-zone-top";
            case BOTTOM:
                return "drop-zone-bottom";
            default:
                return "drop-zone-center";
        }
    }

    private static Region previewRegion(String styleClass) {
        Region region = new Region();
        region.getStyleClass().add(styleClass);
        region.setManaged(false);
        region.setMouseTransparent(true);
        region.setVisible(false);
        return region;
    }
}
