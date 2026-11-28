package io.github.sob1234509876.oc.server.api.world;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

/**
 * A dimension inside the world. Pure information carrier — no DAO is paired
 * with it because dimensions are world content, not a persisted root collection.
 */
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcApiDimension {

    public static final String ID_FIELD = "id";
    public static final String NAME_FIELD = "name";
    public static final String SEED_FIELD = "seed";

    private long id;
    @NonNull
    private String name;
    private long seed;

}
