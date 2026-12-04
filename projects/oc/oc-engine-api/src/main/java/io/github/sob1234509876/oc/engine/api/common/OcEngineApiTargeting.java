package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Shared mixin for every instance that can hold a combat target — shared by
 * {@code OcEngineApiEntityInstance}, {@code OcEngineApiBuildingInstance},
 * {@code OcEngineApiTurretInstance} and {@code OcEngineApiBulletInstance}.
 */
public interface OcEngineApiTargeting {

    /**
     * The instance's current target; {@code empty} means no target. Turrets and projectiles
     * fire on it, and chase orders follow its live position.
     */
    @NonNull
    Optional<@NonNull OcEngineApiEntityInstance> getTarget();

    /**
     * Sets or clears the combat target. Passing {@code null} clears it; the engine drops the
     * target by itself when it dies or leaves the world.
     */
    void setTarget(@Nullable OcEngineApiEntityInstance target);

}
