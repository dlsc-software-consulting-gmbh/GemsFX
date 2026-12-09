package com.dlsc.gemsfx.showcase;

import org.junit.jupiter.api.Test;

import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ShowcaseRegistryTest {

    @Test
    public void contextHelpViewHasManualAndDemo() throws Exception {
        ShowcaseEntry entry = ShowcaseRegistry.findByName("Context Help View");

        assertNotNull(entry);
        assertEquals("context-help-view", entry.manual());
        assertTrue(entry.hasDemo());
        try (InputStream manual = entry.openManual()) {
            assertNotNull(manual);
            assertTrue(manual.read() >= 0);
        }
        assertTrue(entry.loadDemoSource().contains("class ContextHelpViewApp"));
    }
}
