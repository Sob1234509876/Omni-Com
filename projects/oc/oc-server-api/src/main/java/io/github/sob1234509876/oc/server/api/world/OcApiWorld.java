package io.github.sob1234509876.oc.server.api.world;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;

/**
 * The persistent world state. The repository currently holds the single default
 * world under the fixed id {@code "default"}; the id stays a string so further
 * worlds can be added without a schema break.
 */
@Data
@NoArgsConstructor
public class OcApiWorld {

    public static final String ID_FIELD = "id";
    public static final String CREATION_TIME_FIELD = "creationTime";
    public static final String CONTENT_VERSION_FIELD = "contentVersion";
    public static final String SEED_FIELD = "seed";

    @Id
    private String id;
    private long creationTime;
    private long contentVersion;
    private long seed;

}
