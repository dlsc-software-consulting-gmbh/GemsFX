package com.dlsc.gemsfx.help;

import com.dlsc.gemsfx.FxTestBase;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.AccessibleRole;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import org.junit.Test;

import java.util.Arrays;
import java.util.Set;

import static org.junit.Assert.*;

/**
 * Unit tests for {@link HelpPane}.
 */
public class HelpPaneTest extends FxTestBase {

    @Test
    public void manualLayoutSettingsAreNotExposed() {
        Set<String> paneMethods = Set.of("automaticLayoutProperty", "isAutomaticLayout", "setAutomaticLayout",
                "offsetInPixelsProperty", "getOffsetInPixels", "setOffsetInPixels");
        Set<String> markerMethods = Set.of("getLineDirection", "withLineDirection", "getTextLocation",
                "withTextLocation", "getHandleLocation", "withHandleLocation", "getOffset", "withOffset");
        assertTrue(Arrays.stream(HelpPane.class.getDeclaredMethods()).noneMatch(method -> paneMethods.contains(method.getName())));
        assertTrue(Arrays.stream(HelpPane.HelpMarker.class.getDeclaredMethods()).noneMatch(method -> markerMethods.contains(method.getName())));
    }

    @Test
    public void markerDefaults() {
        HelpPane.HelpMarker marker = new HelpPane.HelpMarker();

        assertEquals("Title", marker.getTitle());
        assertEquals("", marker.getDescription());
        assertNull(marker.getUrl());
    }

    @Test
    public void markerFluentSetters() {
        HelpPane.HelpMarker marker = HelpPane.HelpMarker.create(new StackPane());

        assertSame(marker, marker.withTitle("Name"));
        assertSame(marker, marker.withDescription("Enter a name"));
        assertSame(marker, marker.withURL("https://example.com"));

        assertEquals("Name", marker.getTitle());
        assertEquals("Enter a name", marker.getDescription());
        assertEquals("https://example.com", marker.getUrl());
    }

    @Test
    public void markerTextAndUrlCanBeObservedAndBound() {
        HelpPane.HelpMarker marker = new HelpPane.HelpMarker();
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
        HelpPane.HelpMarker previous = new HelpPane.HelpMarker();
        target.getProperties().put(HelpPane.HELP_CONTEXT_KEY, previous);

        HelpPane.HelpMarker marker = HelpPane.HelpMarker.create(target).withTitle("Name");

        assertNotSame(previous, marker);
        assertSame(marker, target.getProperties().get("help.context"));
        assertEquals("Name", ((HelpPane.HelpMarker) target.getProperties().get("help.context")).getTitle());
    }

    @Test
    public void controlDefaultsAndStylesheet() {
        HelpPane pane = layout(invoke(HelpPane::new));

        assertTrue(pane.getStyleClass().contains("help-pane"));
        assertNotNull(pane.getUserAgentStylesheet());
        assertNotNull(pane.getSkin());
        assertNull(pane.getHelpTarget());
        assertFalse(pane.isWrapped());
        assertEquals(Color.WHITE, pane.getWrapPaint());
        assertEquals(AccessibleRole.PARENT, pane.getAccessibleRole());
    }

    @Test
    public void showAndHideHelpUpdateTarget() {
        HelpPane pane = invoke(HelpPane::new);
        StackPane target = new StackPane();
        runFx(() -> pane.showHelp(target));
        assertSame(target, pane.getHelpTarget());
        assertSame(target, pane.helpTargetProperty().get());
        runFx(pane::hideHelp);
        assertNull(pane.getHelpTarget());
    }
}
