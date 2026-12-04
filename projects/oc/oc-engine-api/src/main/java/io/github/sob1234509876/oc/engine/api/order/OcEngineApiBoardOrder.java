package io.github.sob1234509876.oc.engine.api.order;

import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrierInstance;
import lombok.NonNull;

/**
 * Board one carrier: offered on the <em>boarding entity's</em> order queue, not the carrier's.
 * The executor marches towards the carrier owner's live position and, once inside contact range,
 * boards — it leaves the world (no chunk lists it any more) and rides in
 * {@link OcEngineApiCarrierInstance#getEntities()} until a debark order pops it back out. A carrier
 * that is full or filters the executor's tags by name refuses the board: the order is dropped.
 */
public interface OcEngineApiBoardOrder extends OcEngineApiOrder {

    /** The carrier component to ride in; its owner is the vehicle the executor marches towards. */
    @NonNull
    OcEngineApiCarrierInstance getCarrier();

}
