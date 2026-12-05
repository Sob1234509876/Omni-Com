package io.github.sob1234509876.oc.googology.api;

import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.Optional;

public interface OcGggIntegerNumber extends Comparable<@NonNull OcGggIntegerNumber> {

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

    // The domain is the full integers, not the naturals: isPositive/isZero/isNegative form a
    // three-way sign partition (exactly one of them is true for any value).
    boolean isNegative();

    @NonNull
    Optional<@Nullable OcGggBigIntegerNumber> asBigIntegerNumber();

    @NonNull
    Optional<@Nullable OcGggHyperOperationNumber> asHyperOperationNumber();

    @NonNull
    OcGggIntegerNumber add(@NonNull OcGggIntegerNumber number);

    @NonNull
    OcGggIntegerNumber subtract(@NonNull OcGggIntegerNumber number);

    @NonNull
    OcGggIntegerNumber multiply(@NonNull OcGggIntegerNumber number);

    @NonNull
    OcGggIntegerNumber divide(@NonNull OcGggIntegerNumber number);

    @NonNull
    OcGggIntegerNumber power(@NonNull OcGggIntegerNumber number);

    @NonNull
    OcGggIntegerNumber log(@NonNull OcGggIntegerNumber number);

    @NonNull
    OcGggIntegerNumber hyperPower(@NonNull OcGggOrdinal level, @NonNull OcGggIntegerNumber height);

    @NonNull
    OcGggIntegerNumber hyperLog(@NonNull OcGggOrdinal level);

    @NonNull
    OcGggIntegerNumber hyperLog(@NonNull OcGggIntegerNumber base, @NonNull OcGggOrdinal level);
}
