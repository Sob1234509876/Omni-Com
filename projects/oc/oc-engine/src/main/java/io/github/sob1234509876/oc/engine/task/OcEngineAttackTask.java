package io.github.sob1234509876.oc.engine.task;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurretInstance;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NonNull;
import lombok.ToString;

/**
 * Point a turret at an entity and let the combat system acquire and fire on it: routing the task
 * writes the target onto the turret instance ({@code setTarget}), where the combat system reads it
 * ahead of automatic acquisition and clears it once the target dies.
 */
@Getter
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class OcEngineAttackTask extends OcEngineAbstractTask {

    @NonNull
    private final OcEngineTurretInstance turretInstance;

    @NonNull
    private final OcEngineApiEntityInstance target;

    public OcEngineAttackTask(@NonNull String issuer, long creationTick,
            @NonNull OcEngineTurretInstance turretInstance,
            @NonNull OcEngineApiEntityInstance target) {
        super(issuer, creationTick);
        this.turretInstance = turretInstance;
        this.target = target;
    }
}
