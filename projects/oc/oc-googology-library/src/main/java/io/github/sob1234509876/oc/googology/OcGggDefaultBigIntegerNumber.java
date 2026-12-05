package io.github.sob1234509876.oc.googology;

import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggHyperOperationNumber;
import io.github.sob1234509876.oc.googology.api.OcGggNaturalNumber;
import io.github.sob1234509876.oc.googology.api.OcGggOrdinal;
import lombok.*;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.Optional;
import java.util.WeakHashMap;

@Getter
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public class OcGggDefaultBigIntegerNumber implements OcGggBigIntegerNumber {

    @NonNull
    private static final WeakHashMap<@NonNull BigInteger, @NonNull OcGggDefaultBigIntegerNumber> CACHE = new WeakHashMap<>();


    @NonNull
    public static OcGggDefaultBigIntegerNumber of(@NonNull BigInteger bigInteger) {
        if (CACHE.containsKey(bigInteger))
            return CACHE.get(bigInteger);

        var t = new OcGggDefaultBigIntegerNumber(bigInteger);
        CACHE.put(bigInteger, t);
        return t;
    }

    @NonNull
    private final BigInteger bigInteger;

    @Override
    public boolean isZero() {
        return bigInteger.equals(BigInteger.ZERO);
    }

    @Override
    public boolean isDefaultBase() {
        return bigInteger.equals(BigInteger.valueOf(DEFAULT_BASE));
    }

    @Override
    public boolean isPositive() {
        return bigInteger.signum() > 0;
    }

    @Override
    public @NonNull Optional<@Nullable OcGggBigIntegerNumber> asBigIntegerNumber() {
        return Optional.of(this);
    }

    @Override
    public @NonNull Optional<@Nullable OcGggHyperOperationNumber> asHyperOperationNumber() {
        return Optional.empty();
    }

    @Override
    public @NonNull OcGggNaturalNumber add(@NonNull OcGggNaturalNumber number) {
        if (number instanceof OcGggBigIntegerNumber n) {
            var res = bigInteger.add(n.getBigInteger());

            if (res.abs().compareTo(BIG_INT_LIMIT) < 0) {
                return OcGggDefaultBigIntegerNumber.of(res);
            }
            // An arbitrary sum has no standard hyper shape of its own, so leaving the exact domain is
            // an error until the owner decides how such results should be approximated.
            throw new ArithmeticException("addition result leaves the exact big integer domain");
        }
        // Adding anything to a tower of this scale changes nothing the exact domain could register,
        // so the receiver itself is the answer.
        return this;
    }

    @Override
    public @NonNull OcGggNaturalNumber subtract(@NonNull OcGggNaturalNumber number) {
        return null;
    }

    @Override
    public @NonNull OcGggNaturalNumber multiply(@NonNull OcGggNaturalNumber number) {
        return null;
    }

    @Override
    public @NonNull OcGggNaturalNumber divide(@NonNull OcGggNaturalNumber number) {
        return null;
    }

    @Override
    public @NonNull OcGggNaturalNumber power(@NonNull OcGggNaturalNumber number) {
        return null;
    }

    @Override
    public @NonNull OcGggNaturalNumber log(@NonNull OcGggNaturalNumber number) {
        return null;
    }

    @Override
    public @NonNull OcGggNaturalNumber hyperPower(@NonNull OcGggOrdinal level, @NonNull OcGggNaturalNumber height) {
        return null;
    }

    @Override
    public @NonNull OcGggNaturalNumber hyperLog(@NonNull OcGggOrdinal level, @NonNull OcGggNaturalNumber height) {
        return null;
    }

    @Override
    public int compareTo(@NotNull @NonNull OcGggNaturalNumber o) {
        // Every hyper operation number lives above the exact big integer domain, so the sentinel just
        // past BIG_INT_LIMIT is the smallest value the other side could possibly reach.
        var other = o.asBigIntegerNumber()
                .map(OcGggBigIntegerNumber::getBigInteger)
                .orElse(BIG_INT_LIMIT.add(BigInteger.ONE));
        return bigInteger.compareTo(other);
    }
}
