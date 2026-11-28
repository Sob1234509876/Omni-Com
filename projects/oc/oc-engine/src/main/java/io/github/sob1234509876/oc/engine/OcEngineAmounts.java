package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.NonNull;
import lombok.experimental.UtilityClass;

/**
 * Amount helpers for the engine arithmetic. The API surface types quantities as
 * {@link NaturalNumber} while the simulation needs the concrete {@link Natural} operations
 * (saturating subtract, clamped add, min/max). Everything the engine stores is produced by this
 * module or by content built on {@link Natural}, so the fallback conversion below only guards
 * foreign implementations and stays deterministic.
 */
@UtilityClass
public class OcEngineAmounts {

    /**
     * The value as a {@link Natural}: identity for {@link Natural}, otherwise the saturated long
     * conversion, which keeps foreign implementations working without pretending to be exact.
     */
    @NonNull
    public Natural natural(@NonNull NaturalNumber value) {
        if (value instanceof Natural natural) {
            return natural;
        }
        return Natural.of(value.toLongSaturated());
    }

    /** Saturating sum of two quantity values. */
    @NonNull
    public Natural add(@NonNull NaturalNumber left, @NonNull NaturalNumber right) {
        return natural(left).add(natural(right));
    }

    /** Saturating difference: {@code left - right}, clamped at zero. */
    @NonNull
    public Natural subtractClamped(@NonNull NaturalNumber left, @NonNull NaturalNumber right) {
        return natural(left).subtractClamped(natural(right));
    }

    /** The smaller of the two quantity values. */
    @NonNull
    public Natural min(@NonNull NaturalNumber left, @NonNull NaturalNumber right) {
        return natural(left).min(natural(right));
    }

    /** The larger of the two quantity values. */
    @NonNull
    public Natural max(@NonNull NaturalNumber left, @NonNull NaturalNumber right) {
        return natural(left).max(natural(right));
    }

    /** Whether {@code left} is strictly smaller than {@code right}. */
    public boolean lessThan(@NonNull NaturalNumber left, @NonNull NaturalNumber right) {
        return natural(left).compareTo(natural(right)) < 0;
    }

    /** Whether {@code left} is greater than or equal to {@code right}. */
    public boolean atLeast(@NonNull NaturalNumber left, @NonNull NaturalNumber right) {
        return natural(left).compareTo(natural(right)) >= 0;
    }
}
