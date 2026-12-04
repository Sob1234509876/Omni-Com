package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import lombok.NonNull;

/**
 * Shared mixin for every order that names an input and an output inventory — shared by
 * {@code OcEngineApiProductionOrder}, {@code OcEngineApiBuildOrder},
 * {@code OcEngineApiLoadOrder} and {@code OcEngineApiUnloadOrder}. The pipe instance's
 * {@code getOutput()} is deliberately not part of this: it names the single downstream
 * pipe sink, not a transfer payload endpoint.
 */
public interface OcEngineApiInventoryEndpoints {

    /**
     * The pack the goods flow out of (or into, on unload orders) — the payload side of
     * the transfer, used directly when no host can be resolved at the location.
     */
    @NonNull
    OcEngineApiInventoryInstance getOutput();

    /** The pack the goods flow into — the receiving side of the transfer. */
    @NonNull
    OcEngineApiInventoryInstance getInput();

}
