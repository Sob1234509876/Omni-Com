package io.github.sob1234509876.oc.googology.internal;

import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggHyperOperationNumber;
import io.github.sob1234509876.oc.googology.api.OcGggNaturalNumber;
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
    private final OcGggNaturalNumber height;

    @Override
    public boolean isDefaultBase() {
        return true;
    }

    @Override
    public boolean isPositive() {
        return true;
    }

    @Override
    public boolean isStandard() {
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
    public @NonNull OcGggNaturalNumber add(@NonNull OcGggNaturalNumber number) {
        throw unsupported();
    }

    @Override
    public @NonNull OcGggNaturalNumber subtract(@NonNull OcGggNaturalNumber number) {
        throw unsupported();
    }

    @Override
    public @NonNull OcGggNaturalNumber multiply(@NonNull OcGggNaturalNumber number) {
        throw unsupported();
    }

    @Override
    public @NonNull OcGggNaturalNumber divide(@NonNull OcGggNaturalNumber number) {
        throw unsupported();
    }

    @Override
    public @NonNull OcGggNaturalNumber power(@NonNull OcGggNaturalNumber number) {
        throw unsupported();
    }

    @Override
    public @NonNull OcGggNaturalNumber log(@NonNull OcGggNaturalNumber number) {
        throw unsupported();
    }

    @Override
    public @NonNull OcGggNaturalNumber hyperPower(@NonNull OcGggOrdinal level, @NonNull OcGggNaturalNumber height) {
        throw unsupported();
    }

    @Override
    public @NonNull OcGggNaturalNumber hyperLog(@NonNull OcGggOrdinal level, @NonNull OcGggNaturalNumber height) {
        throw unsupported();
    }

    @Override
    public int compareTo(@NonNull OcGggNaturalNumber number) {
        if (!(number instanceof OcGggHyperOperationNumber that)) {
            // A standard tower lives above the exact big integer domain by definition, so any exact
            // number on the other side loses the comparison outright.
            return 1;
        }
        return OcGggHyperOperationNumbers.compare(this, that);
    }

    private static UnsupportedOperationException unsupported() {
        return new UnsupportedOperationException("hyper operation arithmetic is not implemented yet");
    }
}
