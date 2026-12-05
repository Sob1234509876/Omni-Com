package io.github.sob1234509876.oc.googology.api;

import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public interface OcGggOrdinal extends Comparable<@NonNull OcGggOrdinal> {

    boolean isZero();

    boolean isFinite();

    boolean isCountable();

    boolean isAleph();

    boolean isRegular();

    boolean isSuccessor();

    @Nullable
    OcGggOrdinal getPredecessor();

    @NonNull
    Optional<@Nullable OcGggOrdinal> getFsElement(int n);

}
