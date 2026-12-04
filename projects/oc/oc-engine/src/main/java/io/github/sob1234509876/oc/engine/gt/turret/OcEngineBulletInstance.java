package io.github.sob1234509876.oc.engine.gt.turret;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiBulletInstance;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiBulletInstance}:
 * the live half of the bullet pair. The engine keeps the remaining flight time and the shooter's id
 * (so a bullet never hits the entity that fired it) as extra implementation fields; the bullet flies
 * in its owning chunk's {@code entities} list, which is what the server push observes. The target
 * records what the shot was aimed at; flight itself is rotation only.
 */
@Data
public class OcEngineBulletInstance
        implements OcEngineApiBulletInstance {

    @NonNull
    private final String id;

    @NonNull
    private final OcEngineBullet type;

    private double x;

    private double y;

    private double rotation;

    /** Remaining flight ticks; the combat system removes the bullet when it reaches zero. */
    @EqualsAndHashCode.Exclude
    private long remainingLifespan;

    /** Id of the entity or building that fired this bullet; excluded from value identity. */
    @EqualsAndHashCode.Exclude
    @Nullable
    private String shooterId;

    /** What the shot was aimed at; {@code null} when fired without an explicit order. */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @NonNull
    private Optional<@NonNull OcEngineApiEntityInstance> target = Optional.empty();

    /**
     * Creates an instance without the type deep copy; prefer the factory in the root package, which
     * fills the remaining lifespan from the type.
     */
    public OcEngineBulletInstance(@NonNull String id, @NonNull OcEngineBullet type) {
        this.id = id;
        this.type = type;
        this.remainingLifespan = type.getLifespan();
    }

    /** Arms or clears the aimed-at entity; {@code null} clears it. */
    @Override
    public void setTarget(@Nullable OcEngineApiEntityInstance target) {
        this.target = Optional.ofNullable(target);
    }
}
