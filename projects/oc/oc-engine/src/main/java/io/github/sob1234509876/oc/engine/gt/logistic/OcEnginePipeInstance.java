package io.github.sob1234509876.oc.engine.gt.logistic;

import io.github.sob1234509876.oc.engine.api.gt.logistic.OcEngineApiPipeInstance;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.NonNull;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.logistic.OcEngineApiPipeInstance}:
 * the live half of the pipe pair. The output inventory is the side items are pushed into; the engine
 * requires it at instantiation time because the API getter is non-null.
 */
@Data
public class OcEnginePipeInstance
        implements OcEngineApiPipeInstance {

    @NonNull
    private final String id;

    @NonNull
    private final OcEnginePipe type;

    @NonNull
    private OcEngineInventoryInstance output;

    @NonNull
    private NaturalNumber flow;

    /**
     * Creates an instance without the type deep copy; prefer the factory in the root package, which
     * fills the flow budget from the type and links the owner.
     */
    public OcEnginePipeInstance(@NonNull String id, @NonNull OcEnginePipe type,
            @NonNull OcEngineInventoryInstance output) {
        this.id = id;
        this.type = type;
        this.output = output;
        this.flow = OcEngineAmounts.natural(type.getMaxFlow());
    }
}
