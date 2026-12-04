package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTileTag;
import lombok.NonNull;

/**
 * Shared mixin for every type restricted to certain terrain — shared by
 * {@code OcEngineApiEntity} and {@code OcEngineApiBuilding}.
 */
public interface OcEngineApiTerrainBound {

    /**
     * The tile tags the type may stand on; empty means "any tile" at the system level.
     * Placement and path finding filter candidate tiles against this list.
     */
    @NonNull
    OccObservableList<@NonNull OcEngineApiTileTag> getTilesCanBeOn();

}
