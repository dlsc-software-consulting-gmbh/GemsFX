package com.dlsc.gemsfx.help;

import com.dlsc.gemsfx.FxTestBase;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.AccessibleRole;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Unit tests for {@link HelpPane}.
 */
public class HelpPaneTest extends FxTestBase {

    @Test
    public void markerDefaults() {
        HelpPane.HelpMarker marker = new HelpPane.HelpMarker();

        assertEquals(HelpPane.HelpMarker.Direction.UP, marker.getLineDirection());
        assertEquals(Side.RIGHT, marker.getTextLocation());
        assertEquals(Pos.CENTER, marker.getHandleLocation());
        assertEquals("Title", marker.getTitle());
        assertEquals("", marker.getDescription());
        assertEquals(1, marker.getOffset(), 0);
        assertNull(marker.getUrl());
    }

    @Test
    public void markerFluentSetters() {
        HelpPane.HelpMarker marker = HelpPane.HelpMarker.create(new StackPane());

        assertSame(marker, marker.setLineDirection(HelpPane.HelpMarker.Direction.DOWN));
        assertSame(marker, marker.setTextLocation(Side.LEFT));
        assertSame(marker, marker.setHandleLocation(Pos.BOTTOM_RIGHT));
        assertSame(marker, marker.setTitle("Name"));
        assertSame(marker, marker.setDescription("Enter a name"));
        assertSame(marker, marker.setOffset(2));
        assertSame(marker, marker.setUrl("https://example.com"));

        assertEquals(HelpPane.HelpMarker.Direction.DOWN, marker.getLineDirection());
        assertEquals(Side.LEFT, marker.getTextLocation());
        assertEquals(Pos.BOTTOM_RIGHT, marker.getHandleLocation());
        assertEquals("Name", marker.getTitle());
        assertEquals("Enter a name", marker.getDescription());
        assertEquals(2, marker.getOffset(), 0);
        assertEquals("https://example.com", marker.getUrl());
    }

    @Test
    public void createAttachesMarkerToNodeAndReplacesExistingMarker() {
        StackPane target = new StackPane();
        HelpPane.HelpMarker previous = new HelpPane.HelpMarker();
        target.getProperties().put(HelpPane.HELP_CONTEXT_KEY, previous);

        HelpPane.HelpMarker marker = HelpPane.HelpMarker.create(target).setTitle("Name");

        assertNotSame(previous, marker);
        assertSame(marker, target.getProperties().get("help.context"));
        assertEquals("Name", ((HelpPane.HelpMarker) target.getProperties().get("help.context")).getTitle());
    }

    @Test
    public void controlDefaultsAndStylesheet() {
        HelpPane pane = layout(invoke(HelpPane::new));

        assertTrue(pane.getStyleClass().contains("help-pane"));
        assertEquals(60, pane.getOffsetInPixels(), 0);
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
