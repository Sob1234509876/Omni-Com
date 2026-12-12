package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineTile;
import io.github.sob1234509876.oc.engine.sim.OcEngineNoiseChunkGenerator;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.springframework.stereotype.Service;

import java.util.List;

// The server's fixed tile palette: the six noise tiles in generator field order, with the
// generator's fixed render colors so an FTP-restored chunk renders exactly like the noise preview
// that produced it. Content no longer ships inside the server (a plugin provides entities,
// buildings, recipes and the player); the terrain palette, though, is part of the codec and chunk
// view contract — the archive stores palette indices and the client renders from the palette — so
// it stays here, deterministic (creation time fixed at 0, no texture; the flat color goes through
// the single color render pipeline).
//
// Dimension aware: the hell dimension answers with the underworld recolor of the same tile table
// (netherrack grass, soul sand beach, lava water; forest/hill/rock unchanged). Names and codec
// indices are identical between the two tables — only the render colors differ — so the FTP
// archive (indices only) needs no migration and a chunk renders surface or hell colors purely by
// which dimension it belongs to.
@Data
@NoArgsConstructor
@Service
public class OcServerTilePaletteService {

    // The hell recolors, "#RRGGBB" like every palette color: deep red netherrack ground, red
    // soul sand shore, orange lava water.
    public static final String HELL_GRASS_COLOR = "#7a1f1f";
    public static final String HELL_SAND_COLOR = "#8a4a3a";
    public static final String HELL_WATER_COLOR = "#e25822";

    // The fixed tile index table of the chunk codec.
    @NonNull
    private final List<@NonNull OcEngineTile> tileTable = List.of(
            new OcEngineTile("water", "Deep water; impassable terrain.", 0L,
                    OcEngineNoiseChunkGenerator.WATER_COLOR),
            new OcEngineTile("sand", "Beach strip along the water line.", 0L,
                    OcEngineNoiseChunkGenerator.SAND_COLOR),
            new OcEngineTile("grass", "Open buildable grass land.", 0L,
                    OcEngineNoiseChunkGenerator.GRASS_COLOR),
            new OcEngineTile("forest", "Moist open land with trees.", 0L,
                    OcEngineNoiseChunkGenerator.FOREST_COLOR),
            new OcEngineTile("hill", "Raised walkable ground.", 0L,
                    OcEngineNoiseChunkGenerator.HILL_COLOR),
            new OcEngineTile("rock", "Impassable rock high ground.", 0L,
                    OcEngineNoiseChunkGenerator.ROCK_COLOR));

    // The hell recolor of the same table: same names, same order, three swapped colors. Built
    // from tileTable so the untouched entries can never drift from the surface table.
    @NonNull
    private final List<@NonNull OcEngineTile> hellTileTable = List.of(
            tile(0, HELL_WATER_COLOR),
            tile(1, HELL_SAND_COLOR),
            tile(2, HELL_GRASS_COLOR),
            tileTable.get(3),
            tileTable.get(4),
            tileTable.get(5));

    // The tile table as plain names, in codec index order; this is the client-facing palette.
    // Names are dimension independent (the archive stores these indices), so one list serves
    // both tables.
    @NonNull
    private final List<@NonNull String> tileNames = tileTable.stream().map(OcEngineTile::getName).toList();

    // The palette of one dimension: the hell recolor for the hell dimension, the surface table
    // for everything else. Keyed on the dimension name — the one piece of dimension identity
    // both the chunk view and the REST layer carry.
    @NonNull
    public List<@NonNull OcEngineTile> tileTableFor(@NonNull String dimensionName) {
        return OcEngine.HELL_DIMENSION_NAME.equals(dimensionName) ? hellTileTable : tileTable;
    }

    // A copy of the table entry at the codec index with one replaced render color.
    @NonNull
    private OcEngineTile tile(int index, @NonNull String color) {
        OcEngineTile source = tileTable.get(index);
        return new OcEngineTile(source.getName(), source.getDescription(), 0L, color);
    }

}
