package io.github.sob1234509876.oc.engine.gt.turret;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurretInstance;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurretInstance}:
 * the live half of the turret pair. {@code ticksSinceAttack} counts up every combat tick; the
 * combat system fires when it reaches {@code ticksPerAttack} and resets it to zero. The explicit
 * target is the attack order state: the combat system aims at it first and falls back to automatic
 * acquisition when it is empty or dead.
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

    /** The explicit fight target; {@code null} hands aiming back to automatic acquisition. */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @NonNull
    private Optional<@NonNull OcEngineApiEntityInstance> target = Optional.empty();

    /**
     * Creates an instance without the type deep copy; prefer the factory in the root package, which
     * links the owner entity or building.
     */
    public OcEngineTurretInstance(@NonNull String id, @NonNull OcEngineTurret type) {
        this.id = id;
        this.type = type;
    }

    /** Arms or clears the explicit target; {@code null} clears it. */
    @Override
    public void setTarget(@Nullable OcEngineApiEntityInstance target) {
        this.target = Optional.ofNullable(target);
    }
}
