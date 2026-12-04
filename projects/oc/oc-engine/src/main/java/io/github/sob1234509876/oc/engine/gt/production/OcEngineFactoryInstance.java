package io.github.sob1234509876.oc.engine.gt.production;

import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactoryInstance;

import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrderQueue;
import io.github.sob1234509876.oc.engine.order.OcEngineOrderQueue;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;
import org.jetbrains.annotations.Nullable;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactoryInstance}:
 * the live half of the factory pair. Production and train orders share the one mixed order queue;
 * the order progress system advances its executing order by the factory's batch capacity per tick.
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
    private OcEngineApiOrderQueue<OcEngineApiOrder> orderQueue = new OcEngineOrderQueue<>();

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
