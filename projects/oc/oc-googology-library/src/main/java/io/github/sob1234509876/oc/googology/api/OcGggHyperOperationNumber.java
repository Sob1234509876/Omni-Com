package io.github.sob1234509876.oc.googology.api;

import lombok.NonNull;

public interface OcGggHyperOperationNumber extends OcGggNaturalNumber {

    @Override
    default boolean isZero() {
        return false;
    }

    @Override
    default boolean isBeyond() {
        return false;
    }

    boolean isStandard();

    // level == 0 -> height >= 1000
    // level == 1 -> height >= 3
    // level >= 2 -> height >= 2
    @NonNull
    OcGggNaturalNumber getHeight();

    // level == 0 -> this == DEFAULT_BASE^height
    // level == 1 -> this == DEFAULT_BASE^^height
    // level == 2 -> this == DEFAULT_BASE^^^height
    // ...
    // level == a (a is a limit ordinal) -> this == DEFAULT_BASE{a[height]}height
    @NonNull
    OcGggOrdinal getLevel();

}
