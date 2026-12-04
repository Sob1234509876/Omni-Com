package io.github.sob1234509876.oc.engine.api.order;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import lombok.NonNull;

/**
 * Chase one target down. The executor steps towards the target's live position every tick while
 * its weapons free fire on whatever comes into range — enemies met on the way take shots but never
 * change the chase. The order completes when the target dies (or leaves the world); it is not
 * progress driven.
 */
public interface OcEngineApiAttackOrder extends OcEngineApiOrder {

    /** The entity to chase and destroy; the chase follows its live position. */
    @NonNull
    OcEngineApiEntityInstance getTarget();

}
