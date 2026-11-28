package io.github.sob1234509876.oc.engine.task;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurretInstance;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NonNull;
import lombok.ToString;

/**
 * Point a turret at a target and let the combat system acquire and fire on it. The target is typed
 * as the API instance ancestor on purpose: entities, buildings and bullets are all legitimate
 * targets, and the combat system resolves the concrete position by instance type.
 */
@Getter
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class OcEngineAttackTask extends OcEngineAbstractTask {

    @NonNull
    private final OcEngineTurretInstance turretInstance;

    @NonNull
    private final OcEngineApiInstanceAncestor<?> target;

    public OcEngineAttackTask(@NonNull String issuer, long creationTick,
            @NonNull OcEngineTurretInstance turretInstance,
            @NonNull OcEngineApiInstanceAncestor<?> target) {
        super(issuer, creationTick);
        this.turretInstance = turretInstance;
        this.target = target;
    }
}
