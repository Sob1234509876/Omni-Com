package io.github.sob1234509876.oc.engine.api.gt;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.container.OcEngineApiActionContainer;
import io.github.sob1234509876.oc.engine.api.common.container.OcEngineApiTagContainer;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasHealthMetadata;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasRender;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasShieldMetadata;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasTeam;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasTerrainBound;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasTexture;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrier;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventory;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortal;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilder;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactory;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBullet;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;

public interface OcEngineApiEntity extends OcEngineApiTypeAncestor,
        OcEngineApiHasTexture,
        OcEngineApiHasRender,
        OcEngineApiHasTeam,
        OcEngineApiHasHealthMetadata,
        OcEngineApiHasShieldMetadata,
        OcEngineApiActionContainer,
        OcEngineApiHasTerrainBound,
        OcEngineApiTagContainer<OcEngineApiEntityTag> {

    @NonNull
    OccObservableList<@NonNull OcEngineApiFactory> getFactories();

    @NonNull
    OccObservableList<@NonNull OcEngineApiCarrier> getCarriers();

    @NonNull
    OccObservableList<@NonNull OcEngineApiInventory> getInventories();

    @NonNull
    OccObservableList<@NonNull OcEngineApiPortal> getPortals();

    @NonNull
    OccObservableList<@NonNull OcEngineApiBuilder> getBuilders();

    @NonNull
    OccObservableList<@NonNull OcEngineApiTurret> getTurrets();

    @NonNull
    OccObservableList<@NonNull OcEngineAntiBullet> getAntiBullet();

    @NonNull
    EntityType getEntityType();

    double getMass();

    double getRadius();

    @NonNull
    OcGggIntegerNumber getSize();

    double getAccelerationSpeed();

    // Turning rate in circles per tick (1.0 = a full turn in one tick): additive extension so
    // the registry projection and the movement system can expose/integrate the turning rate
    // plugins configure.
    double getRotationSpeed();

    double getDecelerationSpeed();

    double getMaxSpeed();

}
