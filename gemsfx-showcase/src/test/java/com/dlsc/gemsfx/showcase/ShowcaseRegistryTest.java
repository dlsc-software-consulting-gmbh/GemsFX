package com.dlsc.gemsfx.showcase;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ShowcaseRegistryTest {

    @Test
    public void contextHelpViewIsRegisteredAsDemoOnly() {
        ShowcaseEntry entry = ShowcaseRegistry.findByName("Context Help View");

        assertNotNull(entry);
        assertNull(entry.manual());
        assertTrue(entry.hasDemo());
        assertNull(entry.openManual());
        assertTrue(entry.loadDemoSource().contains("class ContextHelpViewApp"));
    }
}
