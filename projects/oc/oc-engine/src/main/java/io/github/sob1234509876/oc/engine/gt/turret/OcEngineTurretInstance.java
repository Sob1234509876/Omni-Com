package io.github.sob1234509876.oc.engine.gt.turret;

import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurretInstance;

import lombok.Data;
import lombok.NonNull;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurretInstance}:
 * the live half of the turret pair. {@code ticksSinceAttack} counts up every combat tick; the
 * combat system fires when it reaches {@code ticksPerAttack} and resets it to zero.
 */
@Data
public class OcEngineTurretInstance
        implements OcEngineApiTurretInstance {

    @NonNull
    private final String id;

    @NonNull
    private final OcEngineTurret type;

    private int ticksSinceAttack;

    private double rotation;

    /**
     * Creates an instance without the type deep copy; prefer the factory in the root package, which
     * links the owner entity or building.
     */
    public OcEngineTurretInstance(@NonNull String id, @NonNull OcEngineTurret type) {
        this.id = id;
        this.type = type;
    }
}
