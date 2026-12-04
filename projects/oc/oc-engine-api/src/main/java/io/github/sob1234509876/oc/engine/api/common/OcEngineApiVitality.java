package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.NonNull;

/**
 * Shared mixin for every type that defines a health/shield pool — shared by
 * {@code OcEngineApiEntity} and {@code OcEngineApiBuilding}. These are the per-type
 * ceilings and refill rates for the instance pools of {@code OcEngineApiDamageable}.
 */
public interface OcEngineApiVitality {

    /** The pool ceiling: health an instance of this type can carry at most. */
    @NonNull
    NaturalNumber getMaxHealth();

    /** The health refill per regeneration tick, up to {@link #getMaxHealth()}. */
    @NonNull
    NaturalNumber getHealthRegenerationRate();

    /** The pool ceiling: shield an instance of this type can carry at most. */
    @NonNull
    NaturalNumber getMaxShield();

    /** The shield refill per regeneration tick, up to {@link #getMaxShield()}. */
    @NonNull
    NaturalNumber getShieldRegenerationRate();

}
