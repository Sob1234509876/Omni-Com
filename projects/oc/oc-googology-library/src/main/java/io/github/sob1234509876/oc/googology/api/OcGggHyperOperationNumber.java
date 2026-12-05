package io.github.sob1234509876.oc.googology.api;

import lombok.NonNull;

public interface OcGggHyperOperationNumber extends OcGggIntegerNumber {

    @Override
    default boolean isZero() {
        return false;
    }

    @Override
    default boolean isBeyond() {
        return false;
    }

    // A tower stores an absolute value; the sign is an independent flag. Towers are never zero, so the
    // sign partition here is exactly two-way: isNegative() is the negation of isPositive().
    boolean isNegative();

    boolean isStandard();

    // level == 0 -> height >= 1000
    // level == 1 -> height >= 3
    // level >= 2 -> height >= 2
    @NonNull
    OcGggIntegerNumber getHeight();

    // level == 0 -> this == DEFAULT_BASE^height
    // level == 1 -> this == DEFAULT_BASE^^height
    // level == 2 -> this == DEFAULT_BASE^^^height
    // ...
    // level == a (a is a limit ordinal) -> this == DEFAULT_BASE{a[height]}height
    @NonNull
    OcGggOrdinal getLevel();

}
