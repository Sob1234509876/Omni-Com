package io.github.sob1234509876.oc.googology.api;

import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.Optional;

public interface OcGggNaturalNumber extends Comparable<@NonNull OcGggNaturalNumber> {

    int MAX_BIG_LOG = 1000; // this.asBigInteger() == null || this.asBigInteger() <= DEFAULT_BASE^MAX_BIG_INT_LOG
    int DEFAULT_BASE = 10; // Never changes

    @NonNull
    BigInteger DEFAULT_BASE_BIG_INT = BigInteger.valueOf(DEFAULT_BASE);

    @NonNull
    BigInteger BIG_INT_LIMIT = DEFAULT_BASE_BIG_INT.pow(MAX_BIG_LOG);

    boolean isZero();

    boolean isDefaultBase(); // return this == 10

    boolean isBeyond();

    boolean isPositive();

    @NonNull
    Optional<@Nullable OcGggBigIntegerNumber> asBigIntegerNumber();

    @NonNull
    Optional<@Nullable OcGggHyperOperationNumber> asHyperOperationNumber();

    @NonNull
    OcGggNaturalNumber add(@NonNull OcGggNaturalNumber number);

    @NonNull
    OcGggNaturalNumber subtract(@NonNull OcGggNaturalNumber number);

    @NonNull
    OcGggNaturalNumber multiply(@NonNull OcGggNaturalNumber number);

    @NonNull
    OcGggNaturalNumber divide(@NonNull OcGggNaturalNumber number);

    @NonNull
    OcGggNaturalNumber power(@NonNull OcGggNaturalNumber number);

    @NonNull
    OcGggNaturalNumber log(@NonNull OcGggNaturalNumber number);

    @NonNull
    OcGggNaturalNumber hyperPower(@NonNull OcGggOrdinal level, @NonNull OcGggNaturalNumber height);

    @NonNull
    OcGggNaturalNumber hyperLog(@NonNull OcGggOrdinal level, @NonNull OcGggNaturalNumber height);
}
