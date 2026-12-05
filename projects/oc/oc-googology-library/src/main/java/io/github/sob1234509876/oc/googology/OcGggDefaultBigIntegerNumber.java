package io.github.sob1234509876.oc.googology;

import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggHyperOperationNumber;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggOrdinal;
import io.github.sob1234509876.oc.googology.internal.OcGggHyperOperationNumbers;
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
    private static final WeakHashMap<@NonNull BigInteger, @NonNull OcGggDefaultBigIntegerNumber> cache = new WeakHashMap<>();


    @NonNull
    public static OcGggDefaultBigIntegerNumber of(@NonNull BigInteger bigInteger) {
        if (cache.containsKey(bigInteger))
            return cache.get(bigInteger);

        var t = new OcGggDefaultBigIntegerNumber(bigInteger);
        cache.put(bigInteger, t);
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
    public boolean isNegative() {
        // BigInteger is signed by nature, so the negative flag needs no extra field.
        return bigInteger.signum() < 0;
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
    public int compareTo(@NotNull @NonNull OcGggIntegerNumber o) {
        // A negative tower sits below every exact value: its magnitude tops the exact domain, so
        // with the sign applied nothing exact can be greater. Positive towers keep the sentinel
        // convention: the smallest tower lives just past BIG_INT_LIMIT, so an exact value can
        // never reach one.
        if (o instanceof OcGggHyperOperationNumber tower && tower.isNegative())
            return 1;
        var other = o.asBigIntegerNumber()
                .map(OcGggBigIntegerNumber::getBigInteger)
                .orElse(BIG_INT_LIMIT.add(BigInteger.ONE));
        return bigInteger.compareTo(other);
    }
}
