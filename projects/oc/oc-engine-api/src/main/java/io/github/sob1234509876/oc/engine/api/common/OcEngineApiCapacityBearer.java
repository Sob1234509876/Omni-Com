package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.NonNull;

/**
 * Shared mixin for every instance with a storage budget — shared by
 * {@code OcEngineApiCarrierInstance} and {@code OcEngineApiInventoryInstance}. The
 * budget ceiling is the carrier's {@code getMaxSize()} or the inventory's
 * {@code getSize()}; the live occupancy lives here.
 */
public interface OcEngineApiCapacityBearer {

    /** The storage space already used; never exceeds the holder's size budget. */
    @NonNull
    NaturalNumber getUsedSpace();

    /** Sets the used space; the transfer and load systems are the writers. */
    void setUsedSpace(@NonNull NaturalNumber usedSpace);

}
