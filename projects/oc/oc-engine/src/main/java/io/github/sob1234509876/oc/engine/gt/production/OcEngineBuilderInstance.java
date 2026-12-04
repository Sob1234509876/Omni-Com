package io.github.sob1234509876.oc.engine.gt.production;

import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilderInstance;

import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrderQueue;
import io.github.sob1234509876.oc.engine.order.OcEngineOrderQueue;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;
import org.jetbrains.annotations.Nullable;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilderInstance}:
 * the live half of the builder pair. Build orders run through the one order queue; the order
 * progress system advances its executing order by the builder's work speed per tick.
 */
@Data
public class OcEngineBuilderInstance
        implements OcEngineApiBuilderInstance {

    @NonNull
    private final String id;

    @NonNull
    private final OcEngineBuilder type;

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
    public OcEngineBuilderInstance(@NonNull String id, @NonNull OcEngineBuilder type) {
        this.id = id;
        this.type = type;
    }
}
