package com.dlsc.gemsfx;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.AccessibleRole;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import org.junit.Test;

import java.util.Arrays;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests for {@link ContextHelpView}.
 */
public class ContextHelpViewTest extends FxTestBase {

    @Test
    public void markerDefaults() {
        ContextHelpView.HelpMarker marker = new ContextHelpView.HelpMarker();

        assertEquals("Title", marker.getTitle());
        assertEquals("", marker.getDescription());
        assertNull(marker.getUrl());
    }

    @Test
    public void markerFluentSetters() {
        ContextHelpView.HelpMarker marker = ContextHelpView.HelpMarker.create(new StackPane());

        assertSame(marker, marker.withTitle("Name"));
        assertSame(marker, marker.withDescription("Enter a name"));
        assertSame(marker, marker.withURL("https://example.com"));

        assertEquals("Name", marker.getTitle());
        assertEquals("Enter a name", marker.getDescription());
        assertEquals("https://example.com", marker.getUrl());
    }

    @Test
    public void markerTextAndUrlCanBeObservedAndBound() {
        ContextHelpView.HelpMarker marker = new ContextHelpView.HelpMarker();
        StringProperty title = new SimpleStringProperty("First");
        StringProperty description = new SimpleStringProperty("Details");
        StringProperty url = new SimpleStringProperty("https://example.com");
        marker.titleProperty().bind(title);
        marker.descriptionProperty().bind(description);
        marker.urlProperty().bind(url);

        title.set("Updated");
        description.set("Updated details");
        url.set("https://example.org");
        assertEquals("Updated", marker.getTitle());
        assertEquals("Updated details", marker.getDescription());
        assertEquals("https://example.org", marker.getUrl());
    }

    @Test
    public void createAttachesMarkerToNodeAndReplacesExistingMarker() {
        StackPane target = new StackPane();
        ContextHelpView.HelpMarker previous = new ContextHelpView.HelpMarker();
        target.getProperties().put(ContextHelpView.HELP_CONTEXT_KEY, previous);

        ContextHelpView.HelpMarker marker = ContextHelpView.HelpMarker.create(target).withTitle("Name");

        assertNotSame(previous, marker);
        assertSame(marker, target.getProperties().get("help.context"));
        assertEquals("Name", ((ContextHelpView.HelpMarker) target.getProperties().get("help.context")).getTitle());
    }

    @Test
    public void controlDefaultsAndStylesheet() {
        ContextHelpView pane = layout(invoke(ContextHelpView::new));

        assertTrue(pane.getStyleClass().contains("context-help-view"));
        assertNotNull(pane.getUserAgentStylesheet());
        assertNotNull(pane.getSkin());
        assertNull(pane.getHelpTarget());
        assertTrue(pane.isWrapped());
        assertEquals(Color.WHITE, pane.getWrapBorderColor());
        assertEquals(Color.TRANSPARENT, pane.getWrapBackgroundColor());
        assertEquals(AccessibleRole.PARENT, pane.getAccessibleRole());
    }

    @Test
    public void showAndHideHelpUpdateTarget() {
        ContextHelpView pane = invoke(ContextHelpView::new);
        StackPane target = new StackPane();
        runFx(() -> pane.showHelp(target));
        assertSame(target, pane.getHelpTarget());
        assertSame(target, pane.helpTargetProperty().get());
        runFx(pane::hideHelp);
        assertNull(pane.getHelpTarget());
    }
}
