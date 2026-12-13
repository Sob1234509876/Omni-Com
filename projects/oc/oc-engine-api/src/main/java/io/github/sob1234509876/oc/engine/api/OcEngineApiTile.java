package io.github.sob1234509876.oc.engine.api;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasRender;
import io.github.sob1234509876.oc.engine.api.common.container.OcEngineApiTagContainer;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasTexture;
import lombok.NonNull;

import java.util.List;

public interface OcEngineApiTile extends OcEngineApiTypeAncestor,
        OcEngineApiHasTexture,
        OcEngineApiHasRender,
        OcEngineApiTagContainer<OcEngineApiTileTag> {

    // Terrain generation metadata: a tile can declare the height band it claims when the noise
    // chunk generator picks terrain, and the dimensions it may spawn in. The band is
    // [getSpawnHeightMin(), getSpawnHeightMax()), left closed and right open, so adjacent bands
    // partition the height range without overlap. Null (the default) means the tile does not
    // take part in terrain generation at all — it is content-only until content opts in here.
    default Double getSpawnHeightMin() {
        return null;
    }

    default Double getSpawnHeightMax() {
        return null;
    }

    // The dimension names this tile spawns in; an empty list (the default) admits every
    // dimension, so the built-in surface/hell shared tiles need no boilerplate and future
    // hell-only terrain needs no generator change.
    default @NonNull List<@NonNull String> getSpawnDimensionNames() {
        return List.of();
    }

}
