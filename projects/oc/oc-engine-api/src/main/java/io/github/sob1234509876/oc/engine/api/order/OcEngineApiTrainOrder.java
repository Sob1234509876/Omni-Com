package io.github.sob1234509876.oc.engine.api.order;

import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

/**
 * Train one unit of the given entity type. Offered on a factory's order queue; when the order's
 * work is done the engine spawns the unit next to the factory owner, and with a rally point set
 * the newborn unit immediately receives a move order towards it.
 */
public interface OcEngineApiTrainOrder extends OcEngineApiOrder {

    /** The entity type to materialise on completion. */
    @NonNull
    OcEngineApiEntity getUnit();

    /**
     * Where the trained unit should walk to after spawning; {@code null} leaves the unit standing
     * next to the factory.
     */
    @Nullable
    OcEngineApiLocation getRally();

}
