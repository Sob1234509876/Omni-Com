package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTile;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTileTag;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.render.OcEngineTileRender;
import lombok.Data;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;

import java.net.URL;
import java.util.List;

// Implementation of OcEngineApiTile: one terrain kind of a chunk. Tiles are value-like content
// objects and are shared between all chunks the generator produces, so equals/hashCode (Lombok
// @Data, value based) decide identity, not object identity.
@Data
@RequiredArgsConstructor
public class OcEngineTile implements OcEngineApiTile {

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private final long creationTime;

    // The tile's texture URL; null by default. The flat color path is the color emitted through
    // getRender(); content assigns a real texture asset only when a tile outgrows the single
    // color pipeline.
    @Nullable
    private URL texture = null;

    // The flat fill color of the tile, a "#RRGGBB" string (the render pipeline's input).
    @NonNull
    private String color;

    // The tile tags (buildability surface semantics and the like); empty until content fills
    // them. Entity and building types reference these through their tilesCanBeOn lists.
    @NonNull
    private OccObservableList<@NonNull OcEngineApiTileTag> tags = Occ.list();

    // The terrain generation band [spawnHeightMin, spawnHeightMax) this tile claims when the
    // noise chunk generator picks terrain by height; both null (the default) means the tile
    // never takes part in generation and is content-only. The band is left closed right open,
    // so adjacent tiles partition the height range without overlap.
    @Nullable
    private Double spawnHeightMin = null;

    @Nullable
    private Double spawnHeightMax = null;

    // The dimension names this tile spawns in during terrain generation; empty (the default)
    // admits every dimension. Lets future content pin hell-only terrain by data alone.
    @NonNull
    private List<@NonNull String> spawnDimensionNames = List.of();

    @Override
    @NonNull
    public OcEngineApiRender getRender() {
        // Computed, not stored: the per color shared render always follows the current color, so
        // a recolored tile renders with its new color without any re-registration.
        return OcEngineTileRender.of(color);
    }

}
