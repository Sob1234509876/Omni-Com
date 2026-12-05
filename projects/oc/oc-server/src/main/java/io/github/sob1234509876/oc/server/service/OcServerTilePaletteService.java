package io.github.sob1234509876.oc.server.service;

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
// buildings, recipes and the avatar); the terrain palette, though, is part of the codec and chunk
// view contract — the archive stores palette indices and the client renders from the palette — so
// it stays here, deterministic (creation time fixed at 0, no texture; the flat color goes through
// the single color render pipeline).
@Data
@NoArgsConstructor
@Service
public class OcServerTilePaletteService {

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

    // The tile table as plain names, in codec index order; this is the client-facing palette.
    @NonNull
    private final List<@NonNull String> tileNames = tileTable.stream().map(OcEngineTile::getName).toList();

}
