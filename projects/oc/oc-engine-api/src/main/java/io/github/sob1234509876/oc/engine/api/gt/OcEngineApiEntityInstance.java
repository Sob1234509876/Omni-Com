package io.github.sob1234509876.oc.engine.api.gt;

import io.github.sob1234509876.oc.engine.api.OcEngineApiPreciseLocation;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiAntiBulletBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiBuilderBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiCarrierBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiDamageable;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiFactoryBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiInventoryBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiLocated;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiOrderQueueHost;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiPortalBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiRotatable;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiTargeting;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiTurretBearer;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrierInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortalInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilderInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBulletInstance;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurretInstance;
import lombok.NonNull;

/**
 * The live half of an entity. Every procedural operation of the instance — move, attack move,
 * attack, load, unload and action — runs through {@link #getOrderQueue()}, the single mixed order
 * queue that replaced the former movement target field; production and construction keep their own
 * queues on the factory and builder components.
 */
public interface OcEngineApiEntityInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiEntity>,
        OcEngineApiLocated<OcEngineApiPreciseLocation>,
        OcEngineApiRotatable,
        OcEngineApiDamageable,
        OcEngineApiTargeting,
        OcEngineApiOrderQueueHost,
        OcEngineApiFactoryBearer<OcEngineApiFactoryInstance>,
        OcEngineApiCarrierBearer<OcEngineApiCarrierInstance>,
        OcEngineApiInventoryBearer<OcEngineApiInventoryInstance>,
        OcEngineApiPortalBearer<OcEngineApiPortalInstance>,
        OcEngineApiBuilderBearer<OcEngineApiBuilderInstance>,
        OcEngineApiTurretBearer<OcEngineApiTurretInstance>,
        OcEngineApiAntiBulletBearer<OcEngineAntiBulletInstance> {
}
