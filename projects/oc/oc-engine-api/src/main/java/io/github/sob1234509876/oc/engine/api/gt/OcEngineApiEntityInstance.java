package io.github.sob1234509876.oc.engine.api.gt;

import io.github.sob1234509876.oc.engine.api.OcEngineApiPreciseLocation;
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
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasOrderQueue;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasRotation;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasShield;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasTarget;
import lombok.NonNull;

/**
 * The live half of an entity. Every procedural operation of the instance — move, attack move,
 * attack, load, unload and action — runs through {@link #getOrderQueue()}, the single mixed order
 * queue that replaced the former movement target field; production and construction keep their own
 * queues on the factory and builder components.
 */
public interface OcEngineApiEntityInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiEntity>,
        OcEngineApiHasLocation<OcEngineApiPreciseLocation>,
        OcEngineApiHasRotation,
        OcEngineApiHasHealth,
        OcEngineApiHasShield,
        OcEngineApiHasTarget,
        OcEngineApiHasOrderQueue,
        OcEngineApiFactoryContainer,
        OcEngineApiCarrierContainer,
        OcEngineApiInventoryContainer,
        OcEngineApiPortalContainer,
        OcEngineApiBuilderContainer,
        OcEngineApiTurretContainer,
        OcEngineApiAntiBulletContainer {
}
