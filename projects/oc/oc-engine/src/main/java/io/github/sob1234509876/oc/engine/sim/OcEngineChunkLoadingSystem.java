package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import lombok.NonNull;

/**
 * Phase 100: advances each dimension's world clock, guarantees the origin chunk of every dimension is
 * loaded and rebuilds the per dimension spatial index from the currently loaded chunks. The index
 * rebuild is what makes combat target selection cost proportional to the neighbourhood instead of the
 * whole board, and rebuilding per tick keeps the index consistent with the observable chunk lists
 * without bookkeeping on every spawn and death.
 */
public final class OcEngineChunkLoadingSystem implements OcEngineSimulationSystem {

    @Override
    public @NonNull String name() {
        return "chunk-loading";
    }

    @Override
    public int order() {
        return 100;
    }

    @Override
    public void tick(@NonNull OcEngine engine) {
        for (OcEngineDimension dimension : engine.dimensions()) {
            dimension.setTime(dimension.getTime() + 1);
            dimension.loadChunk(0L, 0L);
            OcEngineGridSpatialIndex index = engine.spatialIndex(dimension);
            index.clear();
            for (OcEngineApiChunk rawChunk : dimension.getLoadedChunks()) {
                if (!(rawChunk instanceof OcEngineChunk chunk)) {
                    continue;
                }
                for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    index.insert(entity);
                }
            }
        }
    }
}
