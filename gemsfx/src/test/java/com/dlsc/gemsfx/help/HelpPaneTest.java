package com.dlsc.gemsfx.help;

import com.dlsc.gemsfx.FxTestBase;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import org.junit.Test;

import java.util.Collections;
import java.util.List;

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
        assertNull(marker.getSelector());
        assertNull(marker.getUrl());
    }

    @Test
    public void markerFluentSetters() {
        HelpPane.HelpMarker marker = HelpPane.HelpMarker.create();

        assertSame(marker, marker.setSelector(".field"));
        assertSame(marker, marker.setLineDirection(HelpPane.HelpMarker.Direction.DOWN));
        assertSame(marker, marker.setTextLocation(Side.LEFT));
        assertSame(marker, marker.setHandleLocation(Pos.BOTTOM_RIGHT));
        assertSame(marker, marker.setTitle("Name"));
        assertSame(marker, marker.setDescription("Enter a name"));
        assertSame(marker, marker.setOffset(2));
        assertSame(marker, marker.setUrl("https://example.com"));

        assertEquals(".field", marker.getSelector());
        assertEquals(HelpPane.HelpMarker.Direction.DOWN, marker.getLineDirection());
        assertEquals(Side.LEFT, marker.getTextLocation());
        assertEquals(Pos.BOTTOM_RIGHT, marker.getHandleLocation());
        assertEquals("Name", marker.getTitle());
        assertEquals("Enter a name", marker.getDescription());
        assertEquals(2, marker.getOffset(), 0);
        assertEquals("https://example.com", marker.getUrl());
    }

    @Test
    public void contextDefaults() {
        HelpPane.HelpContext context = new HelpPane.HelpContext() {
            @Override
            public Node getHelpTargetNode() {
                return null;
            }

            @Override
            public List<HelpPane.HelpMarker> getHelpMarkers() {
                return Collections.emptyList();
            }
        };

        assertFalse(context.isWrapped());
        assertEquals(Color.WHITE, context.getWrapPaint());
    }

    @Test
    public void controlDefaultsAndStylesheet() {
        HelpPane pane = layout(invoke(HelpPane::new));

        assertTrue(pane.getStyleClass().contains("help-pane"));
        assertEquals(60, pane.getOffsetInPixels(), 0);
        assertNotNull(pane.getUserAgentStylesheet());
        assertNotNull(pane.getSkin());
        assertNull(pane.getContext());
        assertEquals(AccessibleRole.PARENT, pane.getAccessibleRole());
    }

    @Test
    public void contextPropertyStoresContext() {
        HelpPane pane = invoke(HelpPane::new);
        HelpPane.HelpContext context = new HelpPane.HelpContext() {
            @Override
            public Node getHelpTargetNode() {
                return null;
            }

            @Override
            public List<HelpPane.HelpMarker> getHelpMarkers() {
                return Collections.emptyList();
            }

            @Override
            public Color getWrapPaint() {
                return Color.WHITE;
            }
        };

        runFx(() -> pane.setContext(context));

        assertSame(context, pane.getContext());
        assertSame(context, pane.contextProperty().get());
    }
}
