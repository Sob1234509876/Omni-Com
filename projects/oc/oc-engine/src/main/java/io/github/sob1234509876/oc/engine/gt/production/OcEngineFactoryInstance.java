package io.github.sob1234509876.oc.engine.gt.production;

import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiProductionOrder;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactoryInstance;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableQueue;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;
import org.jetbrains.annotations.Nullable;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactoryInstance}:
 * the live half of the factory pair. The order queue is observable; the production system works on
 * the head order only, one batch step per tick.
 */
@Data
public class OcEngineFactoryInstance
        implements OcEngineApiFactoryInstance {

    @NonNull
    private final String id;

    @NonNull
    private final OcEngineFactory type;

    private double rotation;

    @NonNull
    private OccObservableQueue<@NonNull OcEngineApiProductionOrder> orders = Occ.queue();

    /** Owner entity or building instance ({@link Object} covers both); excluded from identity. */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Nullable
    private Object owner;

    /**
     * Creates an instance without the type deep copy; prefer the factory in the root package, which
     * links the owner entity or building.
     */
    public OcEngineFactoryInstance(@NonNull String id, @NonNull OcEngineFactory type) {
        this.id = id;
        this.type = type;
    }
}
