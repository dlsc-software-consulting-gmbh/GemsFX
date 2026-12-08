package com.dlsc.gemsfx.help;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;
import org.junit.Test;

import static org.junit.Assert.*;

public class HelpAvailableTest {

    @Test
    public void availabilityTracksMarkersOnRootAndDescendants() {
        StackPane root = new StackPane();
        StackPane child = new StackPane();
        StackPane nested = new StackPane();
        root.getChildren().add(child);
        child.getChildren().add(nested);

        BooleanProperty available = HelpAvailable.helpAvailable(root);
        assertSame(available, HelpAvailable.helpAvailable(root));
        assertFalse(available.get());
        assertFalse(HelpAvailable.isHelpAvailable(root));

        nested.getProperties().put(HelpPane.HELP_CONTEXT_KEY, "not a marker");
        assertFalse(available.get());
        HelpPane.HelpMarker.create(nested);
        assertTrue(available.get());
        assertTrue(HelpAvailable.isHelpAvailable(root));

        HelpPane.HelpMarker.create(root);
        nested.getProperties().remove(HelpPane.HELP_CONTEXT_KEY);
        assertTrue(available.get());
        root.getProperties().put(HelpPane.HELP_CONTEXT_KEY, "not a marker");
        assertFalse(available.get());
        assertFalse(HelpAvailable.isHelpAvailable(root));
    }

    @Test
    public void availabilityTracksAddedAndRemovedSubtrees() {
        StackPane root = new StackPane();
        StackPane child = new StackPane();
        StackPane nested = new StackPane();
        child.getChildren().add(nested);
        HelpPane.HelpMarker.create(nested);
        BooleanProperty available = HelpAvailable.helpAvailable(root);

        root.getChildren().add(child);
        assertTrue(available.get());
        root.getChildren().remove(child);
        assertFalse(available.get());
        nested.getProperties().remove(HelpPane.HELP_CONTEXT_KEY);
        HelpPane.HelpMarker.create(nested);
        assertFalse(available.get());
        root.getChildren().add(child);
        assertTrue(available.get());
        nested.getProperties().remove(HelpPane.HELP_CONTEXT_KEY);
        assertFalse(available.get());
    }

    @Test
    public void boundValueStaysTrueWhenMarkedChildrenAreReplaced() {
        StackPane root = new StackPane();
        Text first = new Text("first");
        Text second = new Text("second");
        HelpPane.HelpMarker.create(first);
        HelpPane.HelpMarker.create(second);
        root.getChildren().add(first);
        BooleanProperty available = HelpAvailable.helpAvailable(root);
        BooleanProperty buttonVisible = new SimpleBooleanProperty();
        buttonVisible.bind(available);
        int[] changes = {0};
        available.addListener((observable, oldValue, newValue) -> changes[0]++);

        assertTrue(buttonVisible.get());
        root.getChildren().setAll(second);
        assertTrue(buttonVisible.get());
        assertEquals(0, changes[0]);
        second.getProperties().remove(HelpPane.HELP_CONTEXT_KEY);
        assertFalse(buttonVisible.get());
        assertEquals(1, changes[0]);
    }
}
