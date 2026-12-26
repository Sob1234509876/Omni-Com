package io.github.sob1234509876.oc.engine.api.gt;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.container.OcEngineApiActionContainer;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasHealthMetadata;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasRender;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasShieldMetadata;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasTerrainBound;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasTexture;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrier;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventory;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortal;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilder;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactory;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBullet;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;
import lombok.NonNull;

public interface OcEngineApiBuilding extends OcEngineApiTypeAncestor,
        OcEngineApiHasTexture,
        OcEngineApiHasRender,
        OcEngineApiHasHealthMetadata,
        OcEngineApiHasShieldMetadata,
        OcEngineApiActionContainer,
        OcEngineApiHasTerrainBound {

    // Mirror of the entity flag (see OcEngineApiEntity#isInvulnerable): an invulnerable building
    // type takes no damage from the combat system, whatever deals it. The creative kill path
    // ignores the flag by design.
    default boolean isInvulnerable() {
        return false;
    }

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

    int getWidth();

    int getHeight();

}
