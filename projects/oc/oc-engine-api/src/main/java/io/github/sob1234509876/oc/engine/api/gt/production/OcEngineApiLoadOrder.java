package io.github.sob1234509876.oc.engine.api.gt.production;

import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import lombok.NonNull;

/**
 * Pick goods up at a location: the carrier takes the goods out of the host at {@link #getLocation()}
 * — its packs considered in priority order, output bus packs first, then plain packs, then the rest,
 * taking the first non-empty pack (list order breaks ties; bus flags only reorder, never restrict) —
 * and the goods flow into the first pack of the carrier's own inventories that still has free space.
 */
public interface OcEngineApiLoadOrder extends OcEngineApiOrder {

    /** The tile the goods are picked up from. */
    @NonNull
    OcEngineApiLocation getLocation();

    /**
     * The pack the goods come out of; used directly when no host can be resolved at the location.
     * Priority anchor of the location side.
     */
    @NonNull
    OcEngineApiInventoryInstance getOutput();

    /**
     * The carrier pack the goods flow into; used directly when the carrier has no pack with free
     * space. Priority anchor of the carrier side.
     */
    @NonNull
    OcEngineApiInventoryInstance getInput();

}
