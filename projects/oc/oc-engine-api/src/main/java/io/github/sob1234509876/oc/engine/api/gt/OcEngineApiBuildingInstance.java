package io.github.sob1234509876.oc.engine.api.gt;

import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiAntiBulletBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiBuilderBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiCarrierBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiDamageable;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiFactoryBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiInventoryBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiLocated;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiPortalBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiTargeting;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiTeamAssignable;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiTurretBearer;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrierInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortalInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilderInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBulletInstance;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurretInstance;
import lombok.NonNull;

public interface OcEngineApiBuildingInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiBuilding>,
        OcEngineApiLocated<OcEngineApiLocation>,
        OcEngineApiDamageable,
        OcEngineApiTargeting,
        OcEngineApiTeamAssignable,
        OcEngineApiFactoryBearer<OcEngineApiFactoryInstance>,
        OcEngineApiCarrierBearer<OcEngineApiCarrierInstance>,
        OcEngineApiInventoryBearer<OcEngineApiInventoryInstance>,
        OcEngineApiPortalBearer<OcEngineApiPortalInstance>,
        OcEngineApiBuilderBearer<OcEngineApiBuilderInstance>,
        OcEngineApiTurretBearer<OcEngineApiTurretInstance>,
        OcEngineApiAntiBulletBearer<OcEngineAntiBulletInstance> {
}
