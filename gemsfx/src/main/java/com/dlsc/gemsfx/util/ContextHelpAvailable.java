package com.dlsc.gemsfx.util;

import com.dlsc.gemsfx.ContextHelpView;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.ListChangeListener;
import javafx.collections.MapChangeListener;
import javafx.collections.WeakListChangeListener;
import javafx.collections.WeakMapChangeListener;
import javafx.scene.Node;
import javafx.scene.Parent;

import java.util.Objects;

/**
 * Provides an observable indication of whether a node or any of its
 * descendants has a {@link ContextHelpView.HelpMarker} or String values for both
 * {@link ContextHelpView#CONTEXT_HELP_TITLE} and
 * {@link ContextHelpView#CONTEXT_HELP_DESCRIPTION}. Changes to the node tree and
 * its help properties are reflected automatically.
 *
 * <p>Observing a tree requires an initial traversal and listeners on its nodes.
 * Adding or removing a subtree requires traversing that subtree. Observing
 * multiple overlapping trees repeats this work; for a one-time check, use
 * {@link #isHelpAvailable(Node)} instead.
 *
 * <pre>{@code
 * showHelpButton.visibleProperty().bind(ContextHelpAvailable.helpAvailable(form));
 * }</pre>
 *
 * <p>As with the JavaFX scene graph, access and changes must occur on the
 * JavaFX application thread when the nodes are attached to a showing scene.
 */
public final class ContextHelpAvailable {

    private static final Object KEY = new Object();

    private ContextHelpAvailable() {
    }

    /**
     * Returns the cached availability property for a node, creating it on
     * first access.
     *
     * @param node the root of the node tree to observe
     * @return the help availability property
     * @throws NullPointerException if {@code node} is null
     */
    public static BooleanProperty helpAvailable(Node node) {
        Objects.requireNonNull(node, "node");
        BooleanProperty property = (BooleanProperty) node.getProperties().get(KEY);
        if (property == null) {
            property = new ContextHelpAvailableProperty(node);
            node.getProperties().put(KEY, property);
        }
        return property;
    }

    /**
     * Checks the current node tree without creating an availability property.
     *
     * @param node the root of the node tree to check
     * @return whether the node or any descendant has a help marker
     * @throws NullPointerException if {@code node} is null
     */
    public static boolean isHelpAvailable(Node node) {
        Objects.requireNonNull(node, "node");
        if (ContextHelpView.HelpMarker.get(node) != null) {
            return true;
        }
        if (node instanceof Parent) {
            for (Node child : ((Parent) node).getChildrenUnmodifiable()) {
                if (isHelpAvailable(child)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static final class ContextHelpAvailableProperty extends SimpleBooleanProperty {

        // Count both sources independently so removing one preserves the other.
        private int markerCount;
        private final MapChangeListener<Object, Object> mapListener = change -> {
            if (ContextHelpView.HELP_CONTEXT_KEY.equals(change.getKey())) {
                if (change.wasRemoved() && change.getValueRemoved() instanceof ContextHelpView.HelpMarker) {
                    markerCount--;
                }
                if (change.wasAdded() && change.getValueAdded() instanceof ContextHelpView.HelpMarker) {
                    markerCount++;
                }
                set(markerCount > 0);
            } else if (ContextHelpView.CONTEXT_HELP_TITLE.equals(change.getKey())
                    || ContextHelpView.CONTEXT_HELP_DESCRIPTION.equals(change.getKey())) {
                String otherKey = ContextHelpView.CONTEXT_HELP_TITLE.equals(change.getKey())
                        ? ContextHelpView.CONTEXT_HELP_DESCRIPTION : ContextHelpView.CONTEXT_HELP_TITLE;
                if (change.getMap().get(otherKey) instanceof String) {
                    if (change.wasRemoved() && change.getValueRemoved() instanceof String) {
                        markerCount--;
                    }
                    if (change.wasAdded() && change.getValueAdded() instanceof String) {
                        markerCount++;
                    }
                    set(markerCount > 0);
                }
            }
        };
        private final WeakMapChangeListener<Object, Object> weakMapListener = new WeakMapChangeListener<>(mapListener);
        private final ListChangeListener<Node> childrenListener = change -> {
            while (change.next()) {
                for (Node removed : change.getRemoved()) {
                    unobserve(removed);
                }
                for (Node added : change.getAddedSubList()) {
                    observe(added);
                }
            }
            set(markerCount > 0);
        };
        private final WeakListChangeListener<Node> weakChildrenListener = new WeakListChangeListener<>(childrenListener);

        private ContextHelpAvailableProperty(Node node) {
            super(node, "helpAvailable", false);
            observe(node);
            set(markerCount > 0);
        }

        private void observe(Node node) {
            node.getProperties().addListener(weakMapListener);
            if (node.getProperties().get(ContextHelpView.HELP_CONTEXT_KEY) instanceof ContextHelpView.HelpMarker) {
                markerCount++;
            }
            if (hasTextHelp(node)) {
                markerCount++;
            }
            if (node instanceof Parent) {
                Parent parent = (Parent) node;
                parent.getChildrenUnmodifiable().addListener(weakChildrenListener);
                for (Node child : parent.getChildrenUnmodifiable()) {
                    observe(child);
                }
            }
        }

        private void unobserve(Node node) {
            node.getProperties().removeListener(weakMapListener);
            if (node.getProperties().get(ContextHelpView.HELP_CONTEXT_KEY) instanceof ContextHelpView.HelpMarker) {
                markerCount--;
            }
            if (hasTextHelp(node)) {
                markerCount--;
            }
            if (node instanceof Parent) {
                Parent parent = (Parent) node;
                parent.getChildrenUnmodifiable().removeListener(weakChildrenListener);
                for (Node child : parent.getChildrenUnmodifiable()) {
                    unobserve(child);
                }
            }
        }

        private boolean hasTextHelp(Node node) {
            return node.getProperties().get(ContextHelpView.CONTEXT_HELP_TITLE) instanceof String
                    && node.getProperties().get(ContextHelpView.CONTEXT_HELP_DESCRIPTION) instanceof String;
        }
    }
}
