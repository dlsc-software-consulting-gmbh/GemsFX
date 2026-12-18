package com.dlsc.gemsfx.docking;

import java.util.Optional;

/**
 * Resolves dockables by ID for a destination pane. Invoked when opening dockables or
 * restoring a layout, never merely when constructing a context or moving an open dockable.
 */
@FunctionalInterface
public interface DockableFactory {

    /**
     * Creates the dockable for the given destination pane and ID.
     * The pane may not yet be populated or attached to a scene, especially during layout
     * restoration. The dockable is not registered with the context until after this call.
     * A later move may transfer the dockable to another pane without invoking this factory again.
     *
     * @param pane the non-null destination pane belonging to the requesting context
     * @param id the requested dockable ID
     * @return the dockable, whose ID must equal the requested ID, or empty if the ID is unknown
     */
    Optional<Dockable> create(DockingPane pane, String id);
}
