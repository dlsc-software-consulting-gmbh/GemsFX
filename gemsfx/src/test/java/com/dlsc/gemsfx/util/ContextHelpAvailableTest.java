package com.dlsc.gemsfx.util;

import com.dlsc.gemsfx.ContextHelpView;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;
import org.junit.Test;

import static org.junit.Assert.*;

public class ContextHelpAvailableTest {

    @Test
    public void availabilityTracksMarkersOnRootAndDescendants() {
        StackPane root = new StackPane();
        StackPane child = new StackPane();
        StackPane nested = new StackPane();
        root.getChildren().add(child);
        child.getChildren().add(nested);

        BooleanProperty available = ContextHelpAvailable.helpAvailable(root);
        assertSame(available, ContextHelpAvailable.helpAvailable(root));
        assertFalse(available.get());
        assertFalse(ContextHelpAvailable.isHelpAvailable(root));

        nested.getProperties().put(ContextHelpView.HELP_CONTEXT_KEY, "not a marker");
        assertFalse(available.get());
        ContextHelpView.HelpMarker.create(nested);
        assertTrue(available.get());
        assertTrue(ContextHelpAvailable.isHelpAvailable(root));

        ContextHelpView.HelpMarker.create(root);
        nested.getProperties().remove(ContextHelpView.HELP_CONTEXT_KEY);
        assertTrue(available.get());
        root.getProperties().put(ContextHelpView.HELP_CONTEXT_KEY, "not a marker");
        assertFalse(available.get());
        assertFalse(ContextHelpAvailable.isHelpAvailable(root));
    }

    @Test
    public void availabilityTracksAddedAndRemovedSubtrees() {
        StackPane root = new StackPane();
        StackPane child = new StackPane();
        StackPane nested = new StackPane();
        child.getChildren().add(nested);
        ContextHelpView.HelpMarker.create(nested);
        BooleanProperty available = ContextHelpAvailable.helpAvailable(root);

        root.getChildren().add(child);
        assertTrue(available.get());
        root.getChildren().remove(child);
        assertFalse(available.get());
        nested.getProperties().remove(ContextHelpView.HELP_CONTEXT_KEY);
        ContextHelpView.HelpMarker.create(nested);
        assertFalse(available.get());
        root.getChildren().add(child);
        assertTrue(available.get());
        nested.getProperties().remove(ContextHelpView.HELP_CONTEXT_KEY);
        assertFalse(available.get());
    }

    @Test
    public void boundValueStaysTrueWhenMarkedChildrenAreReplaced() {
        StackPane root = new StackPane();
        Text first = new Text("first");
        Text second = new Text("second");
        ContextHelpView.HelpMarker.create(first);
        ContextHelpView.HelpMarker.create(second);
        root.getChildren().add(first);
        BooleanProperty available = ContextHelpAvailable.helpAvailable(root);
        BooleanProperty buttonVisible = new SimpleBooleanProperty();
        buttonVisible.bind(available);
        int[] changes = {0};
        available.addListener((observable, oldValue, newValue) -> changes[0]++);

        assertTrue(buttonVisible.get());
        root.getChildren().setAll(second);
        assertTrue(buttonVisible.get());
        assertEquals(0, changes[0]);
        second.getProperties().remove(ContextHelpView.HELP_CONTEXT_KEY);
        assertFalse(buttonVisible.get());
        assertEquals(1, changes[0]);
    }
}
