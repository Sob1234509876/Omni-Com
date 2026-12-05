package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;
import lombok.experimental.UtilityClass;

import java.math.BigInteger;

// Amount helpers for the engine arithmetic. The API surface types quantities as OcGggIntegerNumber
// while the simulation needs the concrete operations (saturating subtract, clamped add, min/max).
// Everything the engine stores is produced by this module or by content built on the exact
// numbers, so the conversion below only guards foreign (beyond scale) implementations and stays
// deterministic: a value outside the exact range saturates at BEYOND instead of pretending to be
// exact.
@UtilityClass
public class OcEngineAmounts {

    @NonNull
    public static final OcGggIntegerNumber ZERO = OcGggBigIntegerNumber.of(BigInteger.ZERO);

    @NonNull
    public static final OcGggIntegerNumber ONE = OcGggBigIntegerNumber.of(BigInteger.ONE);

    // Exact twin of BEYOND; the constant keeps the interface type on the public face while the
    // conversion below needs the concrete shape.
    @NonNull
    private static final OcGggBigIntegerNumber BEYOND_EXACT =
            OcGggBigIntegerNumber.of(OcGggIntegerNumber.BIG_INT_LIMIT);

    // The saturation ceiling: the largest exact standard range value (10^1000). The old engine's
    // unbounded quantity becomes this exact sentinel, so every stored amount stays comparable and
    // arithmetic clamps instead of escaping the exact domain.
    @NonNull
    public static final OcGggIntegerNumber BEYOND = BEYOND_EXACT;

    // Exact amount from a plain long (production costs, batch counts, spawn sizes).
    @NonNull
    public static OcGggIntegerNumber natural(long value) {
        return OcGggBigIntegerNumber.of(BigInteger.valueOf(value));
    }

    // The value as an exact engine amount: identity for exact numbers, otherwise the value's own
    // exact shape, and a beyond scale value saturates to BEYOND.
    @NonNull
    public static OcGggIntegerNumber natural(@NonNull OcGggIntegerNumber value) {
        if (value instanceof OcGggBigIntegerNumber exact) {
            return exact;
        }
        return value.asBigIntegerNumber().orElse(BEYOND_EXACT);
    }

    // Saturating sum of two quantity values: exact while the result fits the standard range,
    // BEYOND beyond it.
    @NonNull
    public static OcGggIntegerNumber add(@NonNull OcGggIntegerNumber left,
            @NonNull OcGggIntegerNumber right) {
        return saturate(natural(left).add(natural(right)));
    }

    // Saturating difference: left - right, clamped at zero.
    @NonNull
    public static OcGggIntegerNumber subtractClamped(@NonNull OcGggIntegerNumber left,
            @NonNull OcGggIntegerNumber right) {
        OcGggIntegerNumber difference = natural(left).subtract(natural(right));
        if (difference.isNegative()) {
            return ZERO;
        }
        return saturate(difference);
    }

    // The smaller of the two quantity values.
    @NonNull
    public static OcGggIntegerNumber min(@NonNull OcGggIntegerNumber left,
            @NonNull OcGggIntegerNumber right) {
        return natural(left).compareTo(natural(right)) <= 0 ? natural(left) : natural(right);
    }

    // The larger of the two quantity values.
    @NonNull
    public static OcGggIntegerNumber max(@NonNull OcGggIntegerNumber left,
            @NonNull OcGggIntegerNumber right) {
        return natural(left).compareTo(natural(right)) >= 0 ? natural(left) : natural(right);
    }

    // Whether left is strictly smaller than right.
    public boolean lessThan(@NonNull OcGggIntegerNumber left, @NonNull OcGggIntegerNumber right) {
        return natural(left).compareTo(natural(right)) < 0;
    }

    // Whether left is greater than or equal to right.
    public boolean atLeast(@NonNull OcGggIntegerNumber left, @NonNull OcGggIntegerNumber right) {
        return natural(left).compareTo(natural(right)) >= 0;
    }

    // Clamps an arithmetic result back into the exact engine range.
    @NonNull
    private static OcGggIntegerNumber saturate(@NonNull OcGggIntegerNumber value) {
        OcGggIntegerNumber exact = natural(value);
        return lessThan(BEYOND, exact) ? BEYOND : exact;
    }
}
