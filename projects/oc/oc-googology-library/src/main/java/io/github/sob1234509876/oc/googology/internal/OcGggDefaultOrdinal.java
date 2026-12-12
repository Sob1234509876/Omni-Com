package io.github.sob1234509876.oc.googology.internal;

import io.github.sob1234509876.oc.googology.api.OcGggOrdinal;
import io.github.sob1234509876.oc.googology.internal.bms.OcGggBmsOrdinal;
import io.github.sob1234509876.oc.googology.internal.btbms.OcGggBtbmsOrdinal;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

// Finite ordinal implementation for the arithmetic kernel: the floor grid and the height
// algebra construct level-0 (and demoted) towers from plain indices, which needs an ordinal
// the library can build itself. Limit ordinals stay caller-supplied; this type only names
// the naturals, so getFsElement is always empty (finite ordinals are not limit ordinals).
public record OcGggDefaultOrdinal(long value) implements OcGggOrdinal {

    @NonNull
    public static OcGggDefaultOrdinal of(long value) {
        if (value < 0)
            throw new ArithmeticException("finite ordinals are non-negative");
        return new OcGggDefaultOrdinal(value);
    }

    @Override
    public boolean isZero() {
        return value == 0;
    }

    @Override
    public boolean isFinite() {
        return true;
    }

    @Override
    public boolean isCountable() {
        return true;
    }

    @Override
    public boolean isAleph() {
        return false;
    }

    @Override
    public boolean isRegular() {
        return value == 1;
    }

    @Override
    public boolean isSuccessor() {
        return value >= 1;
    }

    @Override
    public @Nullable OcGggOrdinal getPredecessor() {
        return value >= 1 ? new OcGggDefaultOrdinal(value - 1) : null;
    }

    @Override
    public @NonNull Optional<@Nullable OcGggOrdinal> getFsElement(int n) {
        return Optional.empty();
    }

    @Override
    public int compareTo(@NonNull OcGggOrdinal other) {
        if (other instanceof OcGggDefaultOrdinal that)
            return Long.compare(value, that.value);
        if (other instanceof OcGggBtbmsOrdinal btbms)
            // BTBMS is the library's default ordinal notation now (the strongest of the extended
            // BMS-family notations with a complete definition). The plain BMS ordinal stays as a
            // supported library notation the non-recursive variant depends on, so both matrix
            // notations keep their finite branch. Delegate to the matrix notation's own order;
            // the finite branch there compares the column count against this value, so negating
            // gives this side's answer.
            return -btbms.compareTo(this);
        if (other instanceof OcGggBmsOrdinal bms)
            return -bms.compareTo(this);
        // Finite ordinals sit below every infinite one; an unknown finite notation is treated as
        // above (its own compareTo decides the direction when it knows this type).
        return other.isFinite() ? 1 : -1;
    }
}
