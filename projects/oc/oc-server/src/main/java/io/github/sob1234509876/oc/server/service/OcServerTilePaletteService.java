package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineTile;
import io.github.sob1234509876.oc.engine.sim.OcEngineNoiseChunkGenerator;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.List;

// The server's fixed tile palette: the six noise tiles in generator field order, copied from the
// generator's own spawn palette (a throwaway generator is the one source of truth — the copy
// carries the render colors AND the generation metadata, so a tile rebuilt from the archive is
// value-equal to the tile the live generator produces). Content no longer ships inside the
// server (a plugin provides entities, buildings, recipes and the player); the terrain palette,
// though, is part of the codec and chunk view contract — the archive stores palette indices and
// the client renders from the palette — so it stays here, deterministic (creation time fixed at
// 0, no texture; the flat color goes through the single color render pipeline).
//
// Dimension aware: the hell dimension answers with the underworld recolor of the same tile table
// (netherrack grass, soul sand beach, lava water; forest/hill/rock unchanged). Names and codec
// indices are identical between the two tables — only the render colors differ — so the FTP
// archive (indices only) needs no migration and a chunk renders surface or hell colors purely by
// which dimension it belongs to.
@Data
@NoArgsConstructor
public class OcServerTilePaletteService {

    // The hell recolors, "#RRGGBB" like every palette color: deep red netherrack open ground,
    // charred crimson woodland, red soul sand shore, dark basalt highlands, blackened rock,
    // orange lava water. Every tile of the table is recolored: the underworld is mostly
    // woodland, so leaving the surface green on the forest tiles painted hell green.
    public static final String HELL_GRASS_COLOR = "#7a1f1f";
    public static final String HELL_FOREST_COLOR = "#4a1414";
    public static final String HELL_SAND_COLOR = "#8a4a3a";
    public static final String HELL_HILL_COLOR = "#5a3d3d";
    public static final String HELL_ROCK_COLOR = "#2e2226";
    public static final String HELL_WATER_COLOR = "#e25822";

    // The fixed tile index table of the chunk codec, in generator field order. Mutable by
    // design: bindLiveTiles re-sources it onto the live dimension generator's tile objects
    // once content plugins have enriched them.
    @NonNull
    private final List<@NonNull OcEngineTile> tileTable =
            new ArrayList<>(new OcEngineNoiseChunkGenerator(0L).getSpawnPalette().stream()
                    .map(OcServerTilePaletteService::copyOf).toList());

    // The hell recolor of the same table: same names, same order, every color swapped. Built
    // from tileTable so the identity metadata can never drift from the surface table.
    @NonNull
    private final List<@NonNull OcEngineTile> hellTileTable = List.of(
            tile(0, HELL_WATER_COLOR),
            tile(1, HELL_SAND_COLOR),
            tile(2, HELL_GRASS_COLOR),
            tile(3, HELL_FOREST_COLOR),
            tile(4, HELL_HILL_COLOR),
            tile(5, HELL_ROCK_COLOR));

    // The tile table as plain names, in codec index order; this is the client-facing palette.
    // Names are dimension independent (the archive stores these indices), so one list serves
    // both tables.
    @NonNull
    private final List<@NonNull String> tileNames = tileTable.stream().map(OcEngineTile::getNameKey).toList();

    // The palette of one dimension: the hell recolor for the hell dimension, the surface table
    // for everything else. Keyed on the dimension name — the one piece of dimension identity
    // both the chunk view and the REST layer carry.
    @NonNull
    public List<@NonNull OcEngineTile> tileTableFor(@NonNull String dimensionName) {
        return OcEngine.HELL_DIMENSION_NAME.equals(dimensionName) ? hellTileTable : tileTable;
    }

    // A value copy of a generator palette entry: same identity and render inputs, same
    // generation metadata, independent object.
    @NonNull
    private static OcEngineTile copyOf(@NonNull OcEngineTile source) {
        var tile = new OcEngineTile(source.getNameKey(), source.getDescriptionKey(), 0L,
                source.getColor());
        tile.setSpawnHeightMin(source.getSpawnHeightMin());
        tile.setSpawnHeightMax(source.getSpawnHeightMax());
        tile.setSpawnDimensionNames(source.getSpawnDimensionNames());
        return tile;
    }

    // Re-sources the surface table onto the live dimension generator's tile objects. The
    // construction-time table holds value copies of a throwaway generator, so content added
    // after the copy (the plugins' tile-tag enrichment — buildable and friends) never reached
    // restored archives: a chunk served from FTP carried tag-less tile types and the build
    // gate dropped every order on restored ground. Binding swaps the table entries for the
    // generator's own instances, so archive restores and live generation answer identical
    // tile identity. The order must stay the codec's; anything else is a programming error.
    public void bindLiveTiles(@NonNull List<@NonNull OcEngineTile> spawnPalette) {
        if (spawnPalette.size() != tileTable.size()) {
            throw new IllegalStateException("spawn palette size " + spawnPalette.size()
                    + " does not match the codec table " + tileTable.size());
        }
        for (int i = 0; i < spawnPalette.size(); i++) {
            if (!spawnPalette.get(i).getNameKey().equals(tileTable.get(i).getNameKey())) {
                throw new IllegalStateException("spawn palette entry " + i + " is '"
                        + spawnPalette.get(i).getNameKey() + "' but the codec table expects '"
                        + tileTable.get(i).getNameKey() + "'");
            }
            tileTable.set(i, spawnPalette.get(i));
        }
    }

    // A copy of the table entry at the codec index with one replaced render color.
    @NonNull
    private OcEngineTile tile(int index, @NonNull String color) {
        OcEngineTile tile = copyOf(tileTable.get(index));
        tile.setColor(color);
        return tile;
    }

}
