package io.github.sob1234509876.oc.server.api.world;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Metadata of one generated chunk. Pure information carrier — no DAO is paired
 * with it.
 */
@Data
@NoArgsConstructor
public class OcApiChunkMeta {

    public static final String DIMENSION_ID_FIELD = "dimensionId";
    public static final String X_FIELD = "x";
    public static final String Y_FIELD = "y";
    public static final String CREATION_DATE_FIELD = "creationDate";

    private long dimensionId;
    private long x;
    private long y;
    private long creationDate;

}
