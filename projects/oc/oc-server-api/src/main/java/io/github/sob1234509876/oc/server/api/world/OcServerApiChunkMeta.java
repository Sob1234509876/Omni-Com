package io.github.sob1234509876.oc.server.api.world;

import lombok.Data;
import lombok.NoArgsConstructor;

// Metadata of one generated chunk. Pure information carrier — no DAO is paired with it.
@Data
@NoArgsConstructor
public class OcServerApiChunkMeta {

    public static final String DIMENSION_ID_FIELD = "dimensionId";
    public static final String X_FIELD = "x";
    public static final String Y_FIELD = "y";
    public static final String CREATION_DATE_FIELD = "creationDate";
    public static final String SEED_FIELD = "seed";
    public static final String GENERATION_FIELD = "generation";

    private long dimensionId;
    private long x;
    private long y;
    private long creationDate;

    // The world seed the chunk was generated under. An archive whose seed differs from the
    // live world seed is stale terrain (a fresh world doc means a fresh seed) and is
    // regenerated instead of served -- otherwise old-seed chunks seam against new-seed ones.
    private long seed;

    // The terrain generation scheme the chunk was generated under (the engine service's
    // CHUNK_GENERATION_VERSION). An archive whose generation differs from the live scheme is
    // stale terrain too -- a scheme rewrite changes the height field, the band table and the
    // variant mapping, so scheme-old chunks would seam against scheme-new ones even under the
    // same seed -- and is regenerated instead of served.
    private long generation;

}
