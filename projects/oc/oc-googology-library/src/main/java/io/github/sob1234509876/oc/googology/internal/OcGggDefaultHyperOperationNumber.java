package io.github.sob1234509876.oc.googology.internal;

import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggHyperOperationNumber;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggOrdinal;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.ToString;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

@Getter
@ToString
@EqualsAndHashCode
@RequiredArgsConstructor
final class OcGggDefaultHyperOperationNumber implements OcGggHyperOperationNumber {

    @NonNull
    private final OcGggOrdinal level;

    @NonNull
    private final OcGggIntegerNumber height;

    // The tower stores a magnitude; this flag carries the sign. Lombok generates isNegative()
    // from it, which is exactly the contract method.
    private final boolean negative;

    @Override
    public boolean isDefaultBase() {
        return true;
    }

    @Override
    public boolean isPositive() {
        return !negative;
    }

    @Override
    public boolean isStandard() {
        // Standardness judges the magnitude only, so the sign flag stays out of it.
        return OcGggHyperOperationNumbers.isStandard(this);
    }

    @Override
    public @NonNull Optional<@Nullable OcGggBigIntegerNumber> asBigIntegerNumber() {
        return Optional.empty();
    }

    @Override
    public @NonNull Optional<@Nullable OcGggHyperOperationNumber> asHyperOperationNumber() {
        return Optional.of(this);
    }

    @Override
    public @NonNull OcGggIntegerNumber add(@NonNull OcGggIntegerNumber number) {
        return OcGggHyperOperationNumbers.add(this, number);
    }

    @Override
    public @NonNull OcGggIntegerNumber subtract(@NonNull OcGggIntegerNumber number) {
        return OcGggHyperOperationNumbers.subtract(this, number);
    }

    @Override
    public @NonNull OcGggIntegerNumber multiply(@NonNull OcGggIntegerNumber number) {
        return OcGggHyperOperationNumbers.multiply(this, number);
    }

    @Override
    public @NonNull OcGggIntegerNumber divide(@NonNull OcGggIntegerNumber number) {
        return OcGggHyperOperationNumbers.divide(this, number);
    }

    @Override
    public @NonNull OcGggIntegerNumber power(@NonNull OcGggIntegerNumber number) {
        return OcGggHyperOperationNumbers.power(this, number);
    }

    @Override
    public @NonNull OcGggIntegerNumber log(@NonNull OcGggIntegerNumber number) {
        return OcGggHyperOperationNumbers.log(this, number);
    }

    @Override
    public @NonNull OcGggIntegerNumber hyperPower(@NonNull OcGggOrdinal level, @NonNull OcGggIntegerNumber height) {
        // The receiver is ignored: hyper power is anchored at the default base.
        return OcGggHyperOperationNumbers.hyperPower(level, height);
    }

    @Override
    public @NonNull OcGggIntegerNumber hyperLog(@NonNull OcGggOrdinal level) {
        return OcGggHyperOperationNumbers.hyperLog(this, level);
    }

    @Override
    public @NonNull OcGggIntegerNumber hyperLog(@NonNull OcGggIntegerNumber base, @NonNull OcGggOrdinal level) {
        return OcGggHyperOperationNumbers.hyperLog(this, base, level);
    }

    @Override
    public int compareTo(@NonNull OcGggIntegerNumber number) {
        if (!(number instanceof OcGggHyperOperationNumber that)) {
            // A standard tower's magnitude lives above the exact big integer domain by definition.
            // Sign-aware: a negative tower (magnitude + sign) sits below every exact value, a
            // positive one above every exact value.
            return negative ? -1 : 1;
        }
        return OcGggHyperOperationNumbers.compare(this, that);
    }
}
