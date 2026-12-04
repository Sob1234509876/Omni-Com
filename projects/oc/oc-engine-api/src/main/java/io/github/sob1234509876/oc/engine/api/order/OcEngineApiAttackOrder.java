package io.github.sob1234509876.oc.engine.api.order;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import lombok.NonNull;

/**
 * Chase one target down. The target may be an entity instance (the chase follows its live position
 * every tick) or a building instance (the chase marches on the building's footprint anchor and
 * batters it in contact). The executor steps towards the target every tick while its weapons free
 * fire on whatever comes into range — enemies met on the way take shots but never change the chase.
 * The order completes when the target dies (or leaves the world); it is not progress driven.
 */
public interface OcEngineApiAttackOrder extends OcEngineApiOrder {

    /**
     * The entity or building instance to chase and destroy; the chase follows its live position
     * (entity) or footprint anchor (building).
     */
    @NonNull
    OcEngineApiInstanceAncestor<?> getTarget();

}
