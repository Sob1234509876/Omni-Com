package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.OcEngineApiTile;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTileInstance;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuildingInstance;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.ToString;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

// Implementation of OcEngineApiTileInstance: the live occupant of one chunk cell. The chunk mints
// one instance per cell with t<n> ids (setTile replaces the instance instead of mutating it, so a
// cell's id identifies one tile generation). A building stands on the instance through the engine
// internal setBuilding; the only writers are the build flow (placeBuilding) and building deaths
// (removeBuilding), so content and the server never poke the raw field.
//
// The generated constructor creates the instance for one chunk cell; prefer the chunk's own
// factory paths (setTile / the OcEngineChunk constructor) so ids stay unique per chunk.
@Data
@RequiredArgsConstructor
public class OcEngineTileInstance implements OcEngineApiTileInstance {

    @NonNull
    private final String id;

    @NonNull
    private final OcEngineApiTile type;

    // The building standing on this tile; null while the tile is bare.
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Nullable
    private OcEngineApiBuildingInstance building;

    @Override
    @NonNull
    public Optional<OcEngineApiBuildingInstance> getBuilding() {
        return Optional.ofNullable(building);
    }

    // Engine internal writer for the build flow and combat deaths; not part of any contract.
    void setBuilding(@Nullable OcEngineApiBuildingInstance building) {
        this.building = building;
    }
}
