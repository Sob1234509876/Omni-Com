package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.NonNull;

/**
 * Shared mixin for every instance with a health/shield pool — shared by
 * {@code OcEngineApiEntityInstance} and {@code OcEngineApiBuildingInstance}. The
 * per-type pool ceilings and regeneration rates live on
 * {@code OcEngineApiVitality}; the engine's regeneration phase refills the
 * instance's pools up to those ceilings each tick.
 */
public interface OcEngineApiDamageable {

    /** The instance's current health; the ceiling is the type's max health. */
    @NonNull
    NaturalNumber getHealth();

    /** Sets the current health; damage and regeneration are the writers. */
    void setHealth(@NonNull NaturalNumber health);

    /** The instance's current shield; the ceiling is the type's max shield. */
    @NonNull
    NaturalNumber getShield();

    /** Sets the current shield; damage and regeneration are the writers. */
    void setShield(@NonNull NaturalNumber shield);

}
