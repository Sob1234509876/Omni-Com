package io.github.sob1234509876.oc.googology.api;

import io.github.sob1234509876.oc.googology.OcGggDefaultBigIntegerNumber;
import lombok.NonNull;

import java.math.BigInteger;

public interface OcGggBigIntegerNumber extends OcGggIntegerNumber {

    static OcGggBigIntegerNumber of(@NonNull BigInteger bigInteger) {
        return OcGggDefaultBigIntegerNumber.of(bigInteger);
    }

    @Override
    default boolean isBeyond() {
        return false;
    }

    @NonNull
    BigInteger getBigInteger();

}
