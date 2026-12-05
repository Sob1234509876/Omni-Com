package io.github.sob1234509876.oc.googology.internal;

import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggHyperOperationNumber;
import io.github.sob1234509876.oc.googology.api.OcGggNaturalNumber;
import io.github.sob1234509876.oc.googology.api.OcGggOrdinal;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class OcGggHyperOperationNumbers {

    private static final int MAX_RECURSION = 64;
    private static final int CACHE_LIMIT = 1 << 16;
    private static final Map<CompareKey, Integer> COMPARE_CACHE = new HashMap<>();

    private record CompareKey(OcGggHyperOperationNumber left, OcGggHyperOperationNumber right, long depth) {
    }

    @NonNull
    public static OcGggHyperOperationNumber of(@NonNull OcGggOrdinal level, @NonNull OcGggNaturalNumber height) {
        return new OcGggDefaultHyperOperationNumber(level, height);
    }

    @NonNull
    public static OcGggHyperOperationNumber standardize(@NonNull OcGggHyperOperationNumber number) {
        if (number.isStandard())
            return number;
        // Folding a non-standard shape (10^10^^10 -> 10^^11 style) needs the owner's absorption rules,
        // which are not written down yet; the guard keeps the contract honest until they land.
        throw new UnsupportedOperationException("standardisation of non-standard hyper numbers is not implemented yet");
    }

    static boolean isStandard(@NonNull OcGggHyperOperationNumber number) {
        var level = number.getLevel();
        var height = number.getHeight();
        if (level.isZero())
            return height.compareTo(bigNumber(OcGggNaturalNumber.MAX_BIG_LOG)) >= 0;
        var predecessor = level.getPredecessor();
        if (predecessor != null && predecessor.isZero())
            return height.compareTo(bigNumber(3)) >= 0;
        return height.compareTo(bigNumber(2)) >= 0;
    }

    public static int compare(@NonNull OcGggHyperOperationNumber left, @NonNull OcGggHyperOperationNumber right) {
        return compare(left, right, 0);
    }

    private static int compare(@NonNull OcGggHyperOperationNumber left, @NonNull OcGggHyperOperationNumber right, long depth) {
        var key = new CompareKey(left, right, depth);
        var cached = COMPARE_CACHE.get(key);
        if (cached != null)
            return cached;
        if (COMPARE_CACHE.size() >= CACHE_LIMIT)
            COMPARE_CACHE.clear();
        var result = uncachedCompare(left, right, depth);
        COMPARE_CACHE.put(key, result);
        return result;
    }

    private static int uncachedCompare(@NonNull OcGggHyperOperationNumber left, @NonNull OcGggHyperOperationNumber right, long depth) {
        requireStandard(left);
        requireStandard(right);

        var levelOrder = left.getLevel().compareTo(right.getLevel());
        if (levelOrder == 0) {
            return left.getHeight().compareTo(right.getHeight());
        }
        if (levelOrder < 0) {
            return -compare(right, left, depth);
        }
        return compareHigherLevel(left, right, depth);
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
                return bigNumber(OcGggNaturalNumber.DEFAULT_BASE).compareTo(rightHeight);
            }
            return 1;
        }
        var leftSecondPredecessor = leftPredecessor == null ? null : leftPredecessor.getPredecessor();
        if (leftSecondPredecessor != null && leftSecondPredecessor.compareTo(rightLevel) == 0) {
            // Levels two apart: a height of 2 folds left to 10{leftPredecessor}10, one level above the
            // right side, and the recursive pass settles it the same way; taller heights win outright.
            if (isTwo(leftHeight)) {
                return of(leftPredecessor, bigNumber(OcGggNaturalNumber.DEFAULT_BASE)).compareTo(right);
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
            // sequence, which swaps in a successor level and lets the recursion make progress.
            if (depth >= MAX_RECURSION) {
                return 1;
            }
            var level = fundamentalSequenceElement(leftLevel, leftHeight);
            return compare(of(level, leftHeight), right, depth + 1);
        }
        throw new ArithmeticException("no comparison rule for standard hyper numbers at these levels");
    }

    private static OcGggOrdinal fundamentalSequenceElement(@NonNull OcGggOrdinal level, @NonNull OcGggNaturalNumber height) {
        var index = height.asBigIntegerNumber()
                .map(OcGggBigIntegerNumber::getBigInteger)
                .map(BigInteger::intValueExact)
                .orElseThrow(() -> new ArithmeticException("fundamental sequence index must be an exact int"));
        return level.getFsElement(index)
                .orElseThrow(() -> new ArithmeticException("level has no fundamental sequence element " + index));
    }

    private static boolean isTwo(@NonNull OcGggNaturalNumber number) {
        return number.asBigIntegerNumber()
                .map(OcGggBigIntegerNumber::getBigInteger)
                .map(bigInteger -> bigInteger.equals(BigInteger.TWO))
                .orElse(false);
    }

    @NonNull
    private static OcGggBigIntegerNumber bigNumber(int value) {
        return OcGggBigIntegerNumber.of(BigInteger.valueOf(value));
    }

    private static void requireStandard(@NonNull OcGggHyperOperationNumber number) {
        if (!number.isStandard())
            throw new ArithmeticException("standard form required before comparing hyper numbers");
    }
}
