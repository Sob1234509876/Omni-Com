package io.github.sob1234509876.oc.engine.api.gt;

import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.common.container.OcEngineApiAntiBulletContainer;
import io.github.sob1234509876.oc.engine.api.common.container.OcEngineApiBuilderContainer;
import io.github.sob1234509876.oc.engine.api.common.container.OcEngineApiCarrierContainer;
import io.github.sob1234509876.oc.engine.api.common.container.OcEngineApiFactoryContainer;
import io.github.sob1234509876.oc.engine.api.common.container.OcEngineApiInventoryContainer;
import io.github.sob1234509876.oc.engine.api.common.container.OcEngineApiPortalContainer;
import io.github.sob1234509876.oc.engine.api.common.container.OcEngineApiTurretContainer;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasHealth;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasLocation;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasShield;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasTarget;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasTeam;
import lombok.NonNull;

public interface OcEngineApiBuildingInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiBuilding>,
        OcEngineApiHasLocation<OcEngineApiLocation>,
        OcEngineApiHasHealth,
        OcEngineApiHasShield,
        OcEngineApiHasTarget,
        OcEngineApiHasTeam,
        OcEngineApiFactoryContainer,
        OcEngineApiCarrierContainer,
        OcEngineApiInventoryContainer,
        OcEngineApiPortalContainer,
        OcEngineApiBuilderContainer,
        OcEngineApiTurretContainer,
        OcEngineApiAntiBulletContainer {
}
