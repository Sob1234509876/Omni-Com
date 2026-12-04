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
import java.util.Optional;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.OcEngineApiTile}: one terrain kind
 * of a chunk. Tiles are value-like content objects and are shared between all chunks the generator
 * produces, so {@code equals}/{@code hashCode} (Lombok {@code @Data}, value based) decide identity,
 * not object identity.
 */
@Data
@RequiredArgsConstructor
public class OcEngineTile implements OcEngineApiTile {

    @NonNull
    private String name;

    @NonNull
    private String description;

    private final long creationTime;

    /**
     * The tile's texture URL; empty by default. The flat color path is the {@link #color} emitted
     * through {@link #getRender()}; content assigns a real texture asset only when a tile outgrows
     * the single color pipeline.
     */
    @NonNull
    private Optional<@Nullable URL> texture = Optional.empty();

    /** The flat fill color of the tile, a {@code "#RRGGBB"} string (the render pipeline's input). */
    @NonNull
    private String color;

    /**
     * The tile tags (buildability surface semantics and the like); empty until content fills them.
     * Entity and building types reference these through their {@code tilesCanBeOn} lists.
     */
    @NonNull
    private OccObservableList<@NonNull OcEngineApiTileTag> tags = Occ.list();

    @Override
    @NonNull
    public OcEngineApiRender getRender() {
        // Computed, not stored: the per color shared render always follows the current color, so a
        // recolored tile renders with its new color without any re-registration.
        return OcEngineTileRender.of(color);
    }

}
