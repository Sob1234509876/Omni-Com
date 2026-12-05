package io.github.sob1234509876.oc.googology.internal;

import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggHyperOperationNumber;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggOrdinal;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

// Module-internal kernel for the googology domain. The public statics are the shared arithmetic
// and comparison entry points both implementations delegate to; the module only exports the api
// package, so "public" here is effectively package-private at module level (the kernel would be
// package-private outright if the exact-domain implementation did not live in the root package).
//
// Domain conventions this code relies on:
//   - The exact domain holds any BigInteger (sign included, magnitude unlimited). |v| <= 10^1000
//     is the canonical exact range; a computed magnitude beyond it floors onto the grid as a
//     level-0 tower 10^(digits - 1).
//   - A tower stores a magnitude; the sign is an independent flag and zero never occurs in the
//     tower domain.
//   - Heights are exact numbers by convention; a tower met where an exact height is required is
//     either rejected or treated as "absorbs everything" per operation.
//   - Every arithmetic result is in standard form when its inputs are.
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class OcGggHyperOperationNumbers {

    private static final int MAX_RECURSION = 64;
    private static final int CACHE_LIMIT = 1 << 16;
    // Digit budget under which an exact power is still computed outright instead of gridded.
    private static final long MAX_EXACT_POW_DIGITS = 1_000_000L;
    private static final Map<CompareKey, Integer> cache = new HashMap<>();

    private record CompareKey(OcGggHyperOperationNumber left, OcGggHyperOperationNumber right, long depth) {
    }

    // ---------------------------------------------------------------- factories

    @NonNull
    public static OcGggHyperOperationNumber of(@NonNull OcGggOrdinal level, @NonNull OcGggIntegerNumber height) {
        return new OcGggDefaultHyperOperationNumber(level, height, false);
    }

    @NonNull
    public static OcGggHyperOperationNumber of(@NonNull OcGggOrdinal level, @NonNull OcGggIntegerNumber height, boolean negative) {
        return new OcGggDefaultHyperOperationNumber(level, height, negative);
    }

    public static @NonNull OcGggIntegerNumber standardize(@NonNull OcGggIntegerNumber number) {
        return canonicalize(number);
    }

    // The standard form of a tower: heights of 1 and 2 fold down (10{L}1 = 10, 10{L}2 = 10{L-1}10),
    // the exact height 10^10 folds up to the level-1 tower 10{1}3, and every other shape is its own
    // standard form. Returns an exact number when the folded value leaves the tower domain, so
    // callers comparing magnitudes never see two labels for one value.
    static @NonNull OcGggIntegerNumber canonicalize(@NonNull OcGggIntegerNumber number) {
        var towerOpt = number.asHyperOperationNumber();
        if (towerOpt.isEmpty())
            return number;
        var tower = towerOpt.get();
        var level = tower.getLevel();
        var height = tower.getHeight();
        var exactHeight = exactValue(height);
        if (level.isZero()) {
            if (exactHeight.isEmpty())
                return number;
            var h = exactHeight.get();
            // 10^(10^10) = 10{1}3: the one exact height whose grid base coincides with a taller level.
            if (h.equals(OcGggIntegerNumber.DEFAULT_BASE_BIG_INT.pow(10)))
                return canonicalize(of(OcGggDefaultOrdinal.of(1), exact(BigInteger.valueOf(3))));
            if (h.compareTo(BigInteger.valueOf(OcGggIntegerNumber.MAX_BIG_LOG)) <= 0)
                return exact(OcGggIntegerNumber.DEFAULT_BASE_BIG_INT.pow(h.intValueExact()));
            return number;
        }
        var predecessor = level.getPredecessor();
        if (exactHeight.isPresent() && exactHeight.get().equals(BigInteger.ONE))
            return exact(OcGggIntegerNumber.DEFAULT_BASE_BIG_INT); // 10{L}1 = 10
        if (exactHeight.isPresent() && exactHeight.get().equals(BigInteger.TWO) && predecessor != null)
            return canonicalize(of(predecessor, exact(OcGggIntegerNumber.DEFAULT_BASE_BIG_INT))); // 10{L}2 = 10{L-1}10
        return number;
    }

    static boolean isStandard(@NonNull OcGggHyperOperationNumber number) {
        // Standardness is a property of the magnitude only: the sign flag never participates.
        var level = number.getLevel();
        var height = number.getHeight();
        if (level.isZero())
            return height.compareTo(bigNumber(OcGggIntegerNumber.MAX_BIG_LOG)) >= 0;
        var predecessor = level.getPredecessor();
        if (predecessor != null && predecessor.isZero())
            return height.compareTo(bigNumber(3)) >= 0;
        return height.compareTo(bigNumber(2)) >= 0;
    }

    // ---------------------------------------------------------------- sign-aware comparison

    // Public comparison entry point with the sign prefix in front of the magnitude algebra:
    // a negative value sits below every non-negative one, two negatives order in reverse of
    // their magnitudes, two positives order by magnitude directly.
    public static int compare(@NonNull OcGggHyperOperationNumber left, @NonNull OcGggHyperOperationNumber right) {
        var leftSign = signum(left);
        var rightSign = signum(right);
        if (leftSign != rightSign)
            return Integer.compare(leftSign, rightSign);
        // Towers are never zero, so equal signs are both +-1. Equal magnitudes compare equal
        // under either shared sign, so the magnitude verdict just needs the negation flip.
        var magnitudeOrder = compareMagnitude(left, right);
        return leftSign < 0 ? -magnitudeOrder : magnitudeOrder;
    }

    static int compareMagnitude(@NonNull OcGggHyperOperationNumber left, @NonNull OcGggHyperOperationNumber right) {
        return compareMagnitude(left, right, 0);
    }

    private static int compareMagnitude(@NonNull OcGggHyperOperationNumber left, @NonNull OcGggHyperOperationNumber right, long depth) {
        var key = new CompareKey(left, right, depth);
        var cached = cache.get(key);
        if (cached != null)
            return cached;
        if (cache.size() >= CACHE_LIMIT)
            cache.clear();
        var result = uncachedMagnitudeCompare(left, right, depth);
        cache.put(key, result);
        return result;
    }

    private static int uncachedMagnitudeCompare(@NonNull OcGggIntegerNumber left, @NonNull OcGggIntegerNumber right, long depth) {
        var leftCanonical = canonicalize(left);
        var rightCanonical = canonicalize(right);
        var leftTower = leftCanonical.asHyperOperationNumber();
        var rightTower = rightCanonical.asHyperOperationNumber();
        if (leftTower.isEmpty() || rightTower.isEmpty())
            // The verdict goes through the canonical shapes: re-dispatching the raw arguments
            // would meet the same foldable tower labels again and never terminate.
            return compareUnsigned(leftCanonical, rightCanonical);
        var a = leftTower.get();
        var b = rightTower.get();

        var levelOrder = a.getLevel().compareTo(b.getLevel());
        if (levelOrder == 0) {
            return a.getHeight().compareTo(b.getHeight());
        }
        if (levelOrder < 0) {
            return -compareMagnitude(b, a, depth);
        }
        return compareHigherLevel(a, b, depth);
    }

    private static int compareHigherLevel(@NonNull OcGggHyperOperationNumber left, @NonNull OcGggHyperOperationNumber right, long depth) {
        var leftLevel = left.getLevel();
        var leftHeight = left.getHeight();
        var rightLevel = right.getLevel();
        var rightHeight = right.getHeight();

        var leftPredecessor = leftLevel.getPredecessor();
        if (leftPredecessor != null && leftPredecessor.compareTo(rightLevel) == 0) {
            // Levels one apart: left = 10{rightLevel + 1}leftHeight demotes to 10{rightLevel}(leftHeight - 1).
            // A height of 2 demotes to the plain base, so the pair lands on one level and the heights
            // decide. Any taller height embeds a level-kept tower of at least 10{rightLevel}10, which a
            // standard right side (its own height below its level) can never reach.
            if (isTwo(leftHeight)) {
                return bigNumber(OcGggIntegerNumber.DEFAULT_BASE).compareTo(rightHeight);
            }
            return 1;
        }
        var leftSecondPredecessor = leftPredecessor == null ? null : leftPredecessor.getPredecessor();
        if (leftSecondPredecessor != null && leftSecondPredecessor.compareTo(rightLevel) == 0) {
            // Levels two apart: a height of 2 folds left to 10{leftPredecessor}10, one level above the
            // right side, and the recursive pass settles it the same way; taller heights win outright.
            if (isTwo(leftHeight)) {
                return of(leftPredecessor, bigNumber(OcGggIntegerNumber.DEFAULT_BASE)).compareTo(right);
            }
            return 1;
        }
        var leftThirdPredecessor = leftSecondPredecessor == null ? null : leftSecondPredecessor.getPredecessor();
        if (leftThirdPredecessor != null && leftThirdPredecessor.compareTo(rightLevel) >= 0) {
            // Three or more levels apart the left side is out of reach for a standard right side.
            return 1;
        }
        if (leftPredecessor == null && !leftLevel.isZero()) {
            // Limit ordinal level: left = 10{leftLevel[fundamental index]}leftHeight by the fundamental
            // sequence, which swaps in a successor level and lets the recursion make progress. Some
            // limits cannot enumerate an element for this height (or the index is not an exact int);
            // for those the level order itself is the verdict, by convention.
            if (depth >= MAX_RECURSION) {
                return 1;
            }
            var index = fundamentalSequenceIndex(leftHeight);
            if (index != null) {
                var level = leftLevel.getFsElement(index);
                if (level.isPresent()) {
                    return compareMagnitude(of(level.get(), leftHeight), right, depth + 1);
                }
            }
            return leftLevel.compareTo(rightLevel);
        }
        throw new ArithmeticException("no comparison rule for standard hyper numbers at these levels");
    }

    @Nullable
    private static Integer fundamentalSequenceIndex(@NonNull OcGggIntegerNumber height) {
        return height.asBigIntegerNumber()
                .map(OcGggBigIntegerNumber::getBigInteger)
                .map(bigInteger -> {
                    try {
                        return bigInteger.intValueExact();
                    } catch (ArithmeticException outOfIntRange) {
                        // An index this large cannot be named; the enumeration is unavailable.
                        return null;
                    }
                })
                .orElse(null);
    }

    private static boolean isTwo(@NonNull OcGggIntegerNumber number) {
        return number.asBigIntegerNumber()
                .map(OcGggBigIntegerNumber::getBigInteger)
                .map(bigInteger -> bigInteger.equals(BigInteger.TWO))
                .orElse(false);
    }

    @NonNull
    private static OcGggBigIntegerNumber bigNumber(int value) {
        return OcGggBigIntegerNumber.of(BigInteger.valueOf(value));
    }

    // ---------------------------------------------------------------- integer arithmetic (Z domain)

    // Z addition. Same signs add magnitudes; opposite signs subtract them and keep the larger
    // side's sign; equal opposite magnitudes annihilate to exact zero.
    public static @NonNull OcGggIntegerNumber add(@NonNull OcGggIntegerNumber a, @NonNull OcGggIntegerNumber b) {
        var signA = signum(a);
        var signB = signum(b);
        if (signA == 0)
            return b;
        if (signB == 0)
            return a;
        var magnitudeA = magnitudeOf(a);
        var magnitudeB = magnitudeOf(b);
        if (signA == signB)
            return attachSign(addMagnitudes(magnitudeA, magnitudeB), signA);
        var order = compareUnsigned(magnitudeA, magnitudeB);
        if (order == 0)
            return exact(BigInteger.ZERO);
        // Opposite signs: the sum is the difference of the magnitudes, signed by the dominant side.
        // Exact pairs subtract truly; a dominating tower floors the difference onto itself.
        var dominant = order > 0 ? magnitudeA : magnitudeB;
        var weaker = order > 0 ? magnitudeB : magnitudeA;
        if (dominant.asHyperOperationNumber().isPresent()) {
            return attachSign(dominant, order > 0 ? signA : signB);
        }
        var difference = exactValue(dominant).orElseThrow()
                .subtract(exactValue(weaker).orElseThrow())
                .abs();
        return attachSign(exact(difference), order > 0 ? signA : signB);
    }

    // Z subtraction = addition of the negation, so the whole domain has a result (no saturation):
    // the negation flips the exact sign bit or the tower sign flag, and the add algebra does the rest.
    public static @NonNull OcGggIntegerNumber subtract(@NonNull OcGggIntegerNumber a, @NonNull OcGggIntegerNumber b) {
        return add(a, negate(b));
    }

    // Z multiplication: sign XOR on top of unsigned magnitude products.
    public static @NonNull OcGggIntegerNumber multiply(@NonNull OcGggIntegerNumber a, @NonNull OcGggIntegerNumber b) {
        var signA = signum(a);
        var signB = signum(b);
        if (signA == 0 || signB == 0)
            return exact(BigInteger.ZERO);
        var product = multiplyMagnitudes(magnitudeOf(a), magnitudeOf(b));
        return attachSign(product, signA == signB ? 1 : -1);
    }

    // Z division: magnitude division with sign XOR. The truncation is toward zero (Java's
    // BigInteger.divide semantics, kept deliberately): -7/2 = -3 here, where a floor reading
    // would give -4. Every quotient magnitude is then fitted onto the standard grid.
    public static @NonNull OcGggIntegerNumber divide(@NonNull OcGggIntegerNumber a, @NonNull OcGggIntegerNumber b) {
        var signB = signum(b);
        if (signB == 0)
            throw new ArithmeticException("division by zero");
        var signA = signum(a);
        if (signA == 0)
            return exact(BigInteger.ZERO);
        var quotient = divideMagnitudes(magnitudeOf(a), magnitudeOf(b));
        return attachSign(quotient, signA == signB ? 1 : -1);
    }

    // this^number: 1^b = 1 for any exponent shape, 0^b = 0 with 0^0 undefined, and otherwise the
    // exponent must be exact and non-negative (a negative exponent leaves the integers; a tower
    // exponent cannot yield a representable result).
    public static @NonNull OcGggIntegerNumber power(@NonNull OcGggIntegerNumber a, @NonNull OcGggIntegerNumber b) {
        var exactA = exactValue(a);
        // 1 to any power is 1, whatever the exponent shape.
        if (exactA.isPresent() && exactA.get().equals(BigInteger.ONE))
            return exact(BigInteger.ONE);
        var exponent = exactValue(b);
        if (exponent.isEmpty())
            throw new ArithmeticException("exponent must be an exact integer; a tower exponent cannot yield a representable result");
        var e = exponent.get();
        if (e.signum() < 0)
            throw new ArithmeticException("negative exponent: the power leaves the integers");
        if (signum(a) == 0) {
            if (e.signum() == 0)
                throw new ArithmeticException("0^0 is undefined");
            return exact(BigInteger.ZERO);
        }
        if (e.signum() == 0)
            return exact(BigInteger.ONE);
        var magnitude = powerMagnitudes(magnitudeOf(a), e);
        // A negative base keeps its sign exactly when the exponent is odd.
        return attachSign(magnitude, signum(a) < 0 && e.testBit(0) ? -1 : 1);
    }

    // log_a(b) = floor(log10(b) / log10(a)), the owner's base-change formula. Undefined
    // (ArithmeticException) for a number <= 0 and for a receiver that is not an exact integer
    // greater than 1 (log_1 divides by zero; tower bases stay unsupported). Base 10 answers with
    // its exact algebra; every other base runs the ratio on a 12-decimal scaled log10, because
    // the grid floor would zero out the small bases (log10(2) < 1 would turn log_2(1024) = 10
    // into a division by zero).
    public static @NonNull OcGggIntegerNumber log(@NonNull OcGggIntegerNumber a, @NonNull OcGggIntegerNumber b) {
        if (signum(b) <= 0)
            throw new ArithmeticException("log of a non-positive value is undefined");
        var baseExact = exactValue(a);
        if (baseExact.isEmpty() || baseExact.get().compareTo(BigInteger.ONE) <= 0)
            throw new ArithmeticException("log receiver must be an exact integer greater than 1");
        var numberTower = b.asHyperOperationNumber();
        if (baseExact.get().equals(OcGggIntegerNumber.DEFAULT_BASE_BIG_INT)) {
            // log10(b) / log10(10) = log10(b): the default base answers with its exact algebra.
            if (numberTower.isPresent())
                return logDefaultBaseOfTower(numberTower.get());
            return exact(BigInteger.valueOf(digitCount(exactValue(b).orElseThrow()) - 1L));
        }
        if (numberTower.isPresent()) {
            var numerator = log10Magnitude(b);
            var numeratorExact = exactValue(numerator);
            if (numeratorExact.isEmpty())
                // A tower-shaped log10 outruns any exact-scale denominator (log10(a) <= 1000)
                // and absorbs it on the grid.
                return numerator;
            // The numerator is the value log10(b) itself; scaled it cancels against the scaled
            // denominator like any other base change.
            return exact(numeratorExact.get().multiply(LOG_SCALE).divide(scaledLog10(baseExact.get())));
        }
        return exact(scaledLog10(exactValue(b).orElseThrow()).divide(scaledLog10(baseExact.get())));
    }

    private static final int LOG_SCALE_DIGITS = 12;
    private static final @NonNull BigInteger LOG_SCALE = BigInteger.TEN.pow(LOG_SCALE_DIGITS);

    // floor(log10(x) * 10^12) for a positive exact x: powers of ten are exact, everything else
    // takes log10 of the 15-digit leading mantissa in double precision. The truncation at 15
    // digits perturbs the scaled value by ~1e-4, far inside one unit, and any 15-digit string
    // parses exactly, so the mantissa stays strictly under 10 and the fraction never carries.
    private static @NonNull BigInteger scaledLog10(@NonNull BigInteger positive) {
        var powerOfTen = powerOfTenExponent(positive);
        if (powerOfTen != null)
            return BigInteger.valueOf(powerOfTen).multiply(LOG_SCALE);
        var digits = positive.toString();
        var leading = digits.substring(0, Math.min(15, digits.length()));
        var mantissa = Double.parseDouble(leading) / Math.pow(10, leading.length() - 1);
        var fraction = (long) Math.floor(Math.log10(mantissa) * 1e12);
        return BigInteger.valueOf(digits.length() - 1L).multiply(LOG_SCALE)
                .add(BigInteger.valueOf(fraction));
    }

    // floor(log10(10{L}h)):
    //   L == 0 -> the answer is exactly h (log10(10^h) = h, no approximation).
    //   L >= 1 -> one demotion: log10(10{L}h) = 10{L}(h - 1). Tiny heights fold to exact values
    //             (10{L}1 = 10 -> log 1, 10{L}0 = 1 -> log 0, and the demoted 10{1}2 = 10^10 is
    //             non-standard on the tower grid, so its exact value is returned); every other
    //             demotion (10{1}h' with h' >= 3, 10{L'}h' with L' >= 2, h' >= 2) is standard.
    private static @NonNull OcGggIntegerNumber logDefaultBaseOfTower(@NonNull OcGggHyperOperationNumber tower) {
        var level = tower.getLevel();
        if (level.isZero())
            return tower.getHeight();
        var height = exactValue(tower.getHeight());
        if (height.isEmpty())
            throw new ArithmeticException("log demotion requires an exact height; a tower height cannot be demoted precisely");
        var h = height.get();
        if (h.signum() <= 0)
            return exact(BigInteger.ZERO);
        if (h.equals(BigInteger.ONE))
            return exact(BigInteger.ONE);
        if (h.equals(BigInteger.TWO))
            return exact(OcGggIntegerNumber.DEFAULT_BASE_BIG_INT);
        var predecessor = level.getPredecessor();
        if (h.equals(BigInteger.valueOf(3)) && predecessor != null && predecessor.isZero())
            return exact(BigInteger.TEN.pow(10));
        return of(level, exact(h.subtract(BigInteger.ONE)));
    }

    // Evaluates 10{level}height: the receiver is ignored, the base is anchored at the default
    // base (canonical usage has the receiver be 10; this reading still awaits owner confirmation).
    // Level 0: an exact height in int range yields 10^h, exact inside the domain, the matching
    // level-0 tower beyond it; a tower height (or an out-of-int-range exact one) makes the result
    // unrepresentable in standard form, so it throws (folding rules for such shapes are not
    // settled yet). Level >= 1: build the tower and demand standard form.
    public static @NonNull OcGggIntegerNumber hyperPower(@NonNull OcGggOrdinal level, @NonNull OcGggIntegerNumber height) {
        if (level.isZero()) {
            var h = exactValue(height);
            if (h.isEmpty())
                throw new ArithmeticException("hyper power result beyond standard form: a tower height would need a nested tower");
            var hv = h.get();
            if (hv.signum() < 0)
                throw new ArithmeticException("hyper power with a negative height leaves the integers");
            if (hv.signum() == 0)
                return exact(BigInteger.ONE);
            if (hv.compareTo(BigInteger.valueOf(Integer.MAX_VALUE)) > 0)
                throw new ArithmeticException("hyper power result beyond standard form: the height exceeds the int range");
            return powerOfTen(hv);
        }
        var result = of(level, height);
        if (!result.isStandard())
            throw new ArithmeticException("hyper power result is not in standard form for this level and height");
        return result;
    }

    // Floor hyper-log against 10{level}. Round-trip fast path first: a tower x = 10{L}h answers h
    // when level == L. Simplified contract (placeholder semantics, still awaiting the owner's
    // final call): level > L answers 0 (x below 10{level}1 = 10), level < L echoes the height
    // argument back because x outruns every finite 10{level}k and the owner's "beyond" value is
    // not defined yet. Exact receivers get the small finite-k answer computed directly: level 0
    // is the plain digit count, level >= 1 resolves against the candidate towers 10{level}1 = 10
    // and 10{level}2 (10^10 for levels 1 and 2, beyond the exact domain from level 3 up).
    public static @NonNull OcGggIntegerNumber hyperLog(@NonNull OcGggIntegerNumber x, @NonNull OcGggOrdinal level, @NonNull OcGggIntegerNumber height) {
        if (signum(x) <= 0)
            throw new ArithmeticException("hyper log of a non-positive value is undefined");
        var xTower = x.asHyperOperationNumber();
        if (xTower.isPresent()) {
            var tower = xTower.get();
            var order = level.compareTo(tower.getLevel());
            if (order == 0)
                return tower.getHeight();
            if (order > 0)
                return exact(BigInteger.ZERO);
            return height;
        }
        var xExact = exactValue(x).orElseThrow();
        if (level.isZero())
            return exact(BigInteger.valueOf(digitCount(xExact) - 1L));
        if (!level.isFinite())
            throw new ArithmeticException("hyper log of an exact value at a non-finite level is not implemented yet");
        if (xExact.compareTo(OcGggIntegerNumber.DEFAULT_BASE_BIG_INT) < 0)
            return exact(BigInteger.ZERO);
        if (xExact.compareTo(BigInteger.TEN.pow(10)) < 0)
            return exact(BigInteger.ONE);
        var predecessor = level.getPredecessor();
        var secondPredecessor = predecessor == null ? null : predecessor.getPredecessor();
        if ((predecessor != null && predecessor.isZero()) || (secondPredecessor != null && secondPredecessor.isZero()))
            return exact(BigInteger.TWO);
        return exact(BigInteger.ONE);
    }

    // ---------------------------------------------------------------- magnitude algebra

    // -1/0/+1 sign of any domain value; towers are never zero.
    private static int signum(@NonNull OcGggIntegerNumber x) {
        if (x.isNegative())
            return -1;
        return x.isZero() ? 0 : 1;
    }

    // Sign-stripped form of a value: |v| for exacts, the positive tower for towers.
    private static @NonNull OcGggIntegerNumber magnitudeOf(@NonNull OcGggIntegerNumber x) {
        var exact = exactValue(x);
        if (exact.isPresent())
            return exact(exact.get().abs());
        var tower = x.asHyperOperationNumber().orElseThrow();
        return of(tower.getLevel(), tower.getHeight());
    }

    private static @NonNull OcGggIntegerNumber negate(@NonNull OcGggIntegerNumber x) {
        var exact = exactValue(x);
        if (exact.isPresent())
            return exact(exact.get().negate());
        var tower = x.asHyperOperationNumber().orElseThrow();
        return of(tower.getLevel(), tower.getHeight(), !tower.isNegative());
    }

    private static @NonNull OcGggIntegerNumber attachSign(@NonNull OcGggIntegerNumber unsignedMagnitude, int sign) {
        return sign < 0 ? negate(unsignedMagnitude) : unsignedMagnitude;
    }

    // The value as a plain BigInteger, present exactly when it lives in the exact domain.
    private static @NonNull Optional<BigInteger> exactValue(@NonNull OcGggIntegerNumber x) {
        return x.asBigIntegerNumber().map(OcGggBigIntegerNumber::getBigInteger);
    }

    private static @NonNull OcGggIntegerNumber exact(@NonNull BigInteger value) {
        return OcGggBigIntegerNumber.of(value);
    }

    // Cross-domain unsigned comparison: tower against tower uses the tower algebra, exact against
    // exact uses BigInteger, and mixed pairs follow the LIMIT + 1 sentinel convention (any tower
    // outranks any exact value).
    private static int compareUnsigned(@NonNull OcGggIntegerNumber a, @NonNull OcGggIntegerNumber b) {
        var towerA = a.asHyperOperationNumber();
        var towerB = b.asHyperOperationNumber();
        if (towerA.isPresent() && towerB.isPresent())
            return compareMagnitude(towerA.get(), towerB.get());
        if (towerA.isEmpty() && towerB.isEmpty())
            return exactValue(a).orElseThrow().compareTo(exactValue(b).orElseThrow());
        return towerA.isPresent() ? 1 : -1;
    }

    // Unsigned magnitude addition. Two exacts add truly (grid-fitted when they overflow the
    // canonical range); any tower involved wins by absorption, with a beyond-limit exact operand
    // first floored onto the grid so the larger tower can be picked.
    private static @NonNull OcGggIntegerNumber addMagnitudes(@NonNull OcGggIntegerNumber a, @NonNull OcGggIntegerNumber b) {
        var towerA = a.asHyperOperationNumber();
        var towerB = b.asHyperOperationNumber();
        if (towerA.isEmpty() && towerB.isEmpty())
            return fitOrGrid(exactValue(a).orElseThrow().add(exactValue(b).orElseThrow()));
        if (towerA.isPresent() && towerB.isPresent())
            return compareMagnitude(towerA.get(), towerB.get()) >= 0 ? a : b;
        var tower = towerA.orElseGet(() -> towerB.orElseThrow());
        var exact = exactValue(towerA.isEmpty() ? a : b).orElseThrow();
        return absorbExactIntoTower(tower, exact);
    }

    // A standard tower dwarfs anything the exact domain can name, so an in-range exact operand
    // cannot dent it. A beyond-limit exact operand is floored onto the grid first; then the
    // larger tower absorbs.
    private static @NonNull OcGggIntegerNumber absorbExactIntoTower(@NonNull OcGggHyperOperationNumber tower, @NonNull BigInteger exact) {
        var magnitude = exact.abs();
        if (magnitude.compareTo(OcGggIntegerNumber.BIG_INT_LIMIT) <= 0)
            return tower;
        var gridTower = gridPositive(magnitude);
        return compareMagnitude(tower, gridTower) >= 0 ? tower : gridTower;
    }

    private static @NonNull OcGggIntegerNumber multiplyMagnitudes(@NonNull OcGggIntegerNumber a, @NonNull OcGggIntegerNumber b) {
        var exactA = exactValue(a);
        var exactB = exactValue(b);
        if (exactA.isPresent() && exactB.isPresent())
            return fitOrGrid(exactA.get().multiply(exactB.get()));
        var smallA = materializeSmallTower(a);
        var smallB = materializeSmallTower(b);
        if (smallA.isPresent() && smallB.isPresent())
            return fitOrGrid(smallA.get().multiply(smallB.get()));
        // A true tower is involved: the product lives in log space, c = log10(a) + log10(b) and the
        // product is 10^c, floored onto the standard grid like every other result.
        var c = add(log10Magnitude(a), log10Magnitude(b));
        return powerOfTenValue(c);
    }

    // A level-1 tower of height 1 or 2 names an exact-domain value (10 and 10^10); taller towers
    // and deeper levels are true towers and yield empty.
    private static @NonNull Optional<BigInteger> materializeSmallTower(@NonNull OcGggIntegerNumber x) {
        var exact = exactValue(x);
        if (exact.isPresent())
            return exact;
        var towerOpt = x.asHyperOperationNumber();
        if (towerOpt.isEmpty())
            return Optional.empty();
        var tower = towerOpt.get();
        var height = exactValue(tower.getHeight());
        var predecessor = tower.getLevel().getPredecessor();
        if (height.isPresent() && height.get().equals(BigInteger.ONE) && predecessor == null)
            return Optional.of(OcGggIntegerNumber.DEFAULT_BASE_BIG_INT); // 10{1}1 = 10
        if (height.isPresent() && height.get().equals(BigInteger.TWO)
                && predecessor != null && predecessor.isZero())
            return Optional.of(OcGggIntegerNumber.DEFAULT_BASE_BIG_INT.pow(10)); // 10{1}2 = 10^10
        return Optional.empty();
    }

    // floor(log10) of a magnitude: exact values count digits, level-0 towers answer with their own
    // height, level-1 towers step one height down (log10(10^^H) = 10^^(H - 1), folding down to
    // exacts at the small end), and level >= 2 towers descend a level carrying the stepped tower
    // as the height of the answer (the -1 of the exact identity is absorbed at tower scale).
    private static @NonNull OcGggIntegerNumber log10Magnitude(@NonNull OcGggIntegerNumber x) {
        var exact = exactValue(x);
        if (exact.isPresent())
            return exact(BigInteger.valueOf(digitCount(exact.get().abs()) - 1L));
        var tower = x.asHyperOperationNumber().orElseThrow();
        var level = tower.getLevel();
        var height = tower.getHeight();
        if (level.isZero())
            return height;
        var previousHeight = exactValue(height)
                .map(value -> value.subtract(BigInteger.ONE))
                .orElseThrow(() -> new ArithmeticException("log10 of a beyond-height tower is not implemented yet"));
        if (previousHeight.signum() <= 0)
            return exact(BigInteger.ONE); // 10{L}1 = 10: log10(10) = 1
        var predecessor = level.getPredecessor();
        if (previousHeight.equals(BigInteger.ONE)) {
            // H == 2: the log is 10 for a level-1 tower (10^^2 = 10^10), or a level-1 tower of the
            // stepped height for level >= 2.
            if (predecessor == null || predecessor.isZero())
                return exact(OcGggIntegerNumber.DEFAULT_BASE_BIG_INT);
            return of(predecessor, of(level, exact(previousHeight)));
        }
        if (predecessor == null || predecessor.isZero()) {
            // level 1: 10^^3 -> 10^10 exact; taller stays a level-1 tower one step down.
            if (previousHeight.equals(BigInteger.TWO))
                return exact(OcGggIntegerNumber.DEFAULT_BASE_BIG_INT.pow(10));
            return of(level, exact(previousHeight));
        }
        // level >= 2: log10(10{L}H) = 10{L-1}(10{L}(H - 1) - 1); the -1 is absorbed at tower scale.
        return of(predecessor, of(level, exact(previousHeight)));
    }

    // 10^c in standard form: exact heights within MAX_BIG_LOG materialise as exact values, exact
    // heights beyond stay level-0 towers, and a tower-shaped c folds one height step up
    // (10^(10{L}H) = 10{L}(H + 1)).
    private static @NonNull OcGggIntegerNumber powerOfTenValue(@NonNull OcGggIntegerNumber c) {
        // A negative exponent names a value under 1; the truncated result is zero.
        if (signum(c) < 0)
            return exact(BigInteger.ZERO);
        var exactC = exactValue(c);
        if (exactC.isPresent()) {
            var height = exactC.get();
            if (height.compareTo(BigInteger.valueOf(OcGggIntegerNumber.MAX_BIG_LOG)) <= 0)
                return exact(OcGggIntegerNumber.DEFAULT_BASE_BIG_INT.pow(height.intValueExact()));
            return of(OcGggDefaultOrdinal.of(0), exact(height));
        }
        var tower = c.asHyperOperationNumber().orElseThrow();
        var exactHeight = exactValue(tower.getHeight());
        if (exactHeight.isEmpty())
            // A beyond-height exponent absorbs the +1 height step at tower scale.
            return tower;
        return canonicalize(of(tower.getLevel(), OcGggBigIntegerNumber.of(exactHeight.get().add(BigInteger.ONE))));
    }

    // Unsigned magnitude division, the mirror of multiplication: two exacts divide truly
    // (truncation toward zero), a small tower that names an exact value materialises first, and
    // any true tower pair lives in log space, c = log10(a) - log10(b) with the quotient 10^c
    // floored onto the standard grid like every other result.
    private static @NonNull OcGggIntegerNumber divideMagnitudes(@NonNull OcGggIntegerNumber a, @NonNull OcGggIntegerNumber b) {
        var exactA = exactValue(a);
        var exactB = exactValue(b);
        if (exactA.isPresent() && exactB.isPresent())
            return fitOrGrid(exactA.get().divide(exactB.get()));
        var smallA = materializeSmallTower(a);
        var smallB = materializeSmallTower(b);
        if (smallA.isPresent() && smallB.isPresent())
            return fitOrGrid(smallA.get().divide(smallB.get()));
        // A true tower is involved: the quotient lives in log space, c = log10(a) - log10(b), and
        // a negative c is a quotient under 1 that truncates to zero.
        var c = subtract(log10Magnitude(a), log10Magnitude(b));
        return powerOfTenValue(c);
    }

    // Magnitude power for a > 1, a^b = 10^(b * log10 a): a level-0 tower names its own height as
    // log10 so the height scales by the exponent exactly, level >= 1 towers are grid-
    // indistinguishable from their own log and stay, and exact bases compute truly while the
    // result fits the budget and fall back to b * floor(log10 a) beyond it.
    private static @NonNull OcGggIntegerNumber powerMagnitudes(@NonNull OcGggIntegerNumber magnitude, @NonNull BigInteger exponent) {
        var tower = magnitude.asHyperOperationNumber();
        if (tower.isPresent()) {
            var t = tower.get();
            if (!t.getLevel().isZero())
                // (10{L}h)^e with L >= 1 is grid-indistinguishable from 10{L}h itself.
                return magnitude;
            var height = exactValue(t.getHeight());
            if (height.isEmpty())
                return magnitude;
            // (10^h)^e = 10^(h*e): the height scales by the exponent.
            return of(t.getLevel(), exact(height.get().multiply(exponent)));
        }
        var value = exactValue(magnitude).orElseThrow();
        if (value.equals(BigInteger.ONE))
            return exact(BigInteger.ONE);
        var powerOfTenExponent = powerOfTenExponent(value);
        if (powerOfTenExponent != null) {
            // (10^k)^e = 10^(k*e) exactly on the grid.
            return powerOfTen(BigInteger.valueOf(powerOfTenExponent).multiply(exponent));
        }
        // Exact floor(log10(value)) straight from the digit count; the digit count of v^e is at
        // most (floorLog + 1) * e, so while that bound stays under the compute budget the exact
        // power is calculated outright and only then grid-fitted.
        var floorLog = digitCount(value) - 1;
        var digitBound = BigInteger.valueOf(floorLog + 1L).multiply(exponent);
        if (digitBound.compareTo(BigInteger.valueOf(MAX_EXACT_POW_DIGITS)) <= 0)
            return fitOrGrid(value.pow(exponent.intValueExact()));
        if (floorLog == 0) {
            // Value in [2, 9] with an astronomical exponent: 30103/100000 < log10(2), so the
            // integer division keeps the height a legal floor of floor(log10(v^e)).
            var height = exponent.multiply(BigInteger.valueOf(30103)).divide(BigInteger.valueOf(100000));
            return of(OcGggDefaultOrdinal.of(0), exact(height));
        }
        // Conservative floor-grid height: floorLog <= log10(v) implies e * floorLog is a legal
        // floor of floor(log10(v^e)); the grid never claims more than the true value has.
        return of(OcGggDefaultOrdinal.of(0), exact(BigInteger.valueOf(floorLog).multiply(exponent)));
    }

    // Fits a signed computed value into standard form: inside |v| <= 10^1000 it stays exact,
    // beyond it the value floors onto the grid as the level-0 tower 10^(digits - 1) with the
    // value's own sign.
    private static @NonNull OcGggIntegerNumber fitOrGrid(@NonNull BigInteger value) {
        if (value.abs().compareTo(OcGggIntegerNumber.BIG_INT_LIMIT) <= 0)
            return exact(value);
        var tower = gridPositive(value.abs());
        return value.signum() < 0 ? negate(tower) : tower;
    }

    // The positive level-0 tower 10^(digits - 1) of a positive magnitude: its own floor grid.
    // For an exact power of ten this is the lossless representation, for anything else the floor
    // of the leading decade.
    private static @NonNull OcGggHyperOperationNumber gridPositive(@NonNull BigInteger positiveMagnitude) {
        return of(OcGggDefaultOrdinal.of(0), exact(BigInteger.valueOf(digitCount(positiveMagnitude) - 1L)));
    }

    // 10^height as a standard-form value: exact inside the domain (10^1000 included), the exact
    // matching level-0 tower beyond it.
    private static @NonNull OcGggIntegerNumber powerOfTen(@NonNull BigInteger height) {
        if (height.compareTo(BigInteger.valueOf(OcGggIntegerNumber.MAX_BIG_LOG)) <= 0)
            return exact(OcGggIntegerNumber.DEFAULT_BASE_BIG_INT.pow(height.intValueExact()));
        return of(OcGggDefaultOrdinal.of(0), exact(height));
    }

    // k with value == 10^k, or null when value is not a power of ten. Digit-string based, so it
    // is exact (a log estimate would be off by one for every exact power of ten).
    @Nullable
    private static Long powerOfTenExponent(@NonNull BigInteger positiveValue) {
        var digits = positiveValue.toString();
        if (digits.charAt(0) != '1')
            return null;
        for (int i = 1; i < digits.length(); i++) {
            if (digits.charAt(i) != '0')
                return null;
        }
        return (long) (digits.length() - 1);
    }

    private static int digitCount(@NonNull BigInteger positiveValue) {
        return positiveValue.toString().length();
    }
}
