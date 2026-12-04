package io.github.sob1234509876.oc.engine.api.gt;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.OcEngineApiPreciseLocation;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrierInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortalInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilderInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBulletInstance;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurretInstance;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrderQueue;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

import java.util.Optional;

/**
 * The live half of an entity. Every procedural operation of the instance — move, attack move,
 * attack, load, unload and action — runs through {@link #getOrderQueue()}, the single mixed order
 * queue that replaced the former movement target field; production and construction keep their own
 * queues on the factory and builder components.
 */
public interface OcEngineApiEntityInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiEntity> {

    @NonNull
    OcEngineApiPreciseLocation getLocation();

    void setLocation(@NonNull OcEngineApiPreciseLocation location);

    @Range(from = 0, to = 1)
    double getRotation();

    void setRotation(@Range(from = 0, to = 1) double rotation);

    @NonNull
    NaturalNumber getHealth();

    void setHealth(@NonNull NaturalNumber health);

    @NonNull
    NaturalNumber getShield();

    void setShield(@NonNull NaturalNumber shield);

    @NonNull
    Optional<@NonNull OcEngineApiEntityInstance> getTarget();

    @NonNull
    void setTarget(@Nullable OcEngineApiEntityInstance target);

    /**
     * The instance's mixed procedural order queue (move, attack move, attack, load, unload and
     * action orders run here, in offer order, one at a time). Setting the queue's current value to
     * {@code null} cancels the executing order; removing a pending order drops it before it starts.
     */
    @NonNull
    OcEngineApiOrderQueue<OcEngineApiOrder> getOrderQueue();

    @NonNull
    OccObservableList<@NonNull OcEngineApiFactoryInstance> getFactories();

    @NonNull
    OccObservableList<@NonNull OcEngineApiCarrierInstance> getCarriers();

    @NonNull
    OccObservableList<@NonNull OcEngineApiInventoryInstance> getInventories();

    @NonNull
    OccObservableList<@NonNull OcEngineApiPortalInstance> getPortals();

    @NonNull
    OccObservableList<@NonNull OcEngineApiBuilderInstance> getBuilders();

    @NonNull
    OccObservableList<@NonNull OcEngineApiTurretInstance> getTurrets();

    @NonNull
    OccObservableList<@NonNull OcEngineAntiBulletInstance> getAntiBullet();
}
