package io.github.sob1234509876.oc.engine.api.gt;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiActionBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiAntiBulletBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiBuilderBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiCarrierBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiFactoryBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiInventoryBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiPortalBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiRenderable;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiTerrainBound;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiTextured;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiTurretBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiVitality;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrier;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventory;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortal;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilder;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactory;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBullet;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;

public interface OcEngineApiBuilding extends OcEngineApiTypeAncestor,
        OcEngineApiTextured,
        OcEngineApiRenderable,
        OcEngineApiVitality,
        OcEngineApiActionBearer,
        OcEngineApiTerrainBound,
        OcEngineApiFactoryBearer<OcEngineApiFactory>,
        OcEngineApiCarrierBearer<OcEngineApiCarrier>,
        OcEngineApiInventoryBearer<OcEngineApiInventory>,
        OcEngineApiPortalBearer<OcEngineApiPortal>,
        OcEngineApiBuilderBearer<OcEngineApiBuilder>,
        OcEngineApiTurretBearer<OcEngineApiTurret>,
        OcEngineApiAntiBulletBearer<OcEngineAntiBullet> {

    int getWidth();

    int getHeight();

}
