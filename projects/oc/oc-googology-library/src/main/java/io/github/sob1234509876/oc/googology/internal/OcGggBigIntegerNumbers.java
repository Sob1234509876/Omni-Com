package io.github.sob1234509876.oc.googology.internal;

import io.github.sob1234509876.oc.googology.api.OcGggNaturalNumber;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import java.math.BigInteger;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class OcGggBigIntegerNumbers {

    public static final double DEFAULT_BASE_LOG_2 = Math.log(OcGggNaturalNumber.DEFAULT_BASE) / Math.log(2);

    public static long getLog(@NonNull BigInteger bigInteger) {
        if (bigInteger.compareTo(BigInteger.ZERO) <= 0)
            throw new ArithmeticException();

        return (long) ((bigInteger.bitLength() - 1) / DEFAULT_BASE_LOG_2);
    }

}
