package io.github.sob1234509876.oc.engine.api.order;

import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import lombok.NonNull;

/**
 * Drop goods off at a location: the carrier gives up the first non-empty pack of its own
 * inventories, and the goods flow into the host at {@link #getLocation()}, whose packs are
 * considered in priority order — input bus packs first, then plain packs, then the rest, taking
 * the first pack that still has free space (list order breaks ties inside a priority class; the
 * bus flags only reorder candidates, they never restrict them).
 */
public interface OcEngineApiUnloadOrder extends OcEngineApiOrder {

    /** The tile the goods are delivered to. */
    @NonNull
    OcEngineApiLocation getLocation();

    /**
     * The carrier pack the goods come out of; used directly when no host can be resolved at the
     * location. Priority anchor of the carrier side.
     */
    @NonNull
    OcEngineApiInventoryInstance getOutput();

    /**
     * The pack the goods flow into; used directly when no host can be resolved at the location.
     * Priority anchor of the location side.
     */
    @NonNull
    OcEngineApiInventoryInstance getInput();

}
