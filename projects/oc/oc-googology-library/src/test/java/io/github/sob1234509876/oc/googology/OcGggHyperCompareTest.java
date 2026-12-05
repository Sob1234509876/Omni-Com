package io.github.sob1234509876.oc.googology;

import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggHyperOperationNumber;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggOrdinal;
import io.github.sob1234509876.oc.googology.internal.OcGggHyperOperationNumbers;


import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OcGggHyperCompareTest {

    private static final OcGggOrdinal OMEGA = ordinal(-1);

    // value -2 encodes a limit ordinal above omega whose fundamental sequence cannot be enumerated;
    // value -1 encodes omega (omega[n] = n); non-negative values are the finite ordinals.
    private record TestOrdinal(long value) implements OcGggOrdinal {

        @Override
        public boolean isZero() {
            return value == 0;
        }

        @Override
        public boolean isFinite() {
            return value >= 0;
        }

        @Override
        public boolean isCountable() {
            return true;
        }

        @Override
        public boolean isAleph() {
            return false;
        }

        @Override
        public boolean isRegular() {
            return value == 1;
        }

        @Override
        public boolean isSuccessor() {
            return value >= 1;
        }

        @Override
        public OcGggOrdinal getPredecessor() {
            return value >= 1 ? new TestOrdinal(value - 1) : null;
        }

        @Override
        public Optional<OcGggOrdinal> getFsElement(int n) {
            return value == -1 ? Optional.of(ordinal(n)) : Optional.empty();
        }

        @Override
        public int compareTo(OcGggOrdinal other) {
            var otherValue = ((TestOrdinal) other).value;
            var thisKey = orderKey(value);
            var otherKey = orderKey(otherValue);
            return Long.compare(thisKey, otherKey);
        }

        private static long orderKey(long value) {
            if (value == -2) {
                return Long.MAX_VALUE;
            }
            if (value == -1) {
                return Long.MAX_VALUE - 1;
            }
            return value;
        }
    }

    private static OcGggOrdinal ordinal(long value) {
        return new TestOrdinal(value);
    }

    private static OcGggIntegerNumber number(long value) {
        return OcGggBigIntegerNumber.of(BigInteger.valueOf(value));
    }

    private static OcGggHyperOperationNumber hyper(long level, long height) {
        return OcGggHyperOperationNumbers.of(ordinal(level), number(height));
    }

    private static OcGggHyperOperationNumber negativeHyper(long level, long height) {
        return OcGggHyperOperationNumbers.of(ordinal(level), number(height), true);
    }

    @Test
    void negativeTowerSitsBelowEveryNonNegativeValue() {
        assertTrue(negativeHyper(1, 5).compareTo(hyper(1, 3)) < 0);
        assertTrue(negativeHyper(1, 5).compareTo(number(5)) < 0);
        assertTrue(negativeHyper(1, 5).compareTo(number(0)) < 0);
        assertTrue(number(5).compareTo(negativeHyper(1, 5)) > 0);
        assertTrue(number(0).compareTo(negativeHyper(1, 5)) > 0);
        assertTrue(hyper(1, 3).compareTo(negativeHyper(1, 5)) > 0);
    }

    @Test
    void negativeTowerSitsBelowNegativeExactValues() {
        // -10{1}5 < -7: the tower magnitude dwarfs the exact one, and the shared negative sign
        // reverses the order.
        assertTrue(negativeHyper(1, 5).compareTo(number(-7)) < 0);
        assertTrue(number(-7).compareTo(negativeHyper(1, 5)) > 0);
    }

    @Test
    void sameNegativeMagnitudesOrderInReverse() {
        // -10{1}5 < -10{1}3: bigger magnitude, smaller value.
        assertTrue(negativeHyper(1, 5).compareTo(negativeHyper(1, 3)) < 0);
        assertTrue(negativeHyper(1, 3).compareTo(negativeHyper(1, 5)) > 0);
        assertEquals(0, negativeHyper(1, 4).compareTo(negativeHyper(1, 4)));
        // Across a level gap: -(10{2}3) < -(10{1}9) because 10{2}3 > 10{1}9.
        assertTrue(negativeHyper(2, 3).compareTo(negativeHyper(1, 9)) < 0);
    }

    @Test
    void signFlagsFollowTheThreeWayPartition() {
        assertTrue(hyper(1, 3).isPositive());
        assertFalse(hyper(1, 3).isNegative());
        assertFalse(hyper(1, 3).isZero());
        assertTrue(negativeHyper(1, 3).isNegative());
        assertFalse(negativeHyper(1, 3).isPositive());
        assertTrue(number(-7).isNegative());
        assertFalse(number(-7).isPositive());
        assertFalse(number(-7).isZero());
        assertTrue(number(0).isZero());
        assertFalse(number(0).isNegative());
        assertFalse(number(0).isPositive());
    }

    @Test
    void sameLevelComparesByHeight() {
        assertTrue(hyper(1, 5).compareTo(hyper(1, 3)) > 0);
        assertTrue(hyper(1, 3).compareTo(hyper(1, 5)) < 0);
        assertEquals(0, hyper(1, 4).compareTo(hyper(1, 4)));
    }

    @Test
    void adjacentLevelWithHeightTwoLandsOnThePlainBase() {
        // 10{2}2 = 10{1}10 and 10{1}10 < 10{1}11.
        assertTrue(hyper(2, 2).compareTo(hyper(1, 11)) < 0);
    }

    @Test
    void adjacentLevelWithTallHeightDominates() {
        // 10{2}3 = 10{1}(10{2}2) and 10{2}2 = 10^10 dwarfs the height 11.
        assertTrue(hyper(2, 3).compareTo(hyper(1, 11)) > 0);
    }

    @Test
    void twoLevelGapDominatesAnyStandardHeight() {
        var tallHeight = OcGggHyperOperationNumbers.of(ordinal(2), number(5));
        assertTrue(hyper(3, 3).compareTo(OcGggHyperOperationNumbers.of(ordinal(1), tallHeight)) > 0);
    }

    @Test
    void limitLevelUnfoldsThroughTheFundamentalSequence() {
        // omega[2] = 2, so 10{omega}2 = 10{2}2 exactly.
        assertEquals(0, OcGggHyperOperationNumbers.of(OMEGA, number(2)).compareTo(OcGggHyperOperationNumbers.of(ordinal(2), number(2))));
    }

    @Test
    void unenumerableLimitFallsBackToTheLevelOrder() {
        // The limit above omega cannot enumerate omega's neighbours' neighbourhood at all; the
        // convention lets the level order speak for both directions.
        var noFsLimit = ordinal(-2);
        var expected = Integer.signum(noFsLimit.compareTo(ordinal(2)));
        assertEquals(expected, OcGggHyperOperationNumbers.of(noFsLimit, number(2)).compareTo(OcGggHyperOperationNumbers.of(ordinal(2), number(2))));
        assertEquals(-expected, OcGggHyperOperationNumbers.of(ordinal(2), number(2)).compareTo(OcGggHyperOperationNumbers.of(noFsLimit, number(2))));
    }

    @Test
    void limitLevelSlogRoundTripsItsOwnTowers() {
        // The owner's slog at a limit ordinal level: standardize keeps the limit-level shape
        // (there is no predecessor to fold 10{a}2 through), so the same-level tower answers
        // its own height - slog(10, a, 10{a}2) = 2 and slog(10, a, 10{a}5) = 5.
        assertEquals(0, OcGggHyperOperationNumbers.of(OMEGA, number(2)).hyperLog(OMEGA).compareTo(number(2)));
        assertEquals(0, OcGggHyperOperationNumbers.of(OMEGA, number(5)).hyperLog(OMEGA).compareTo(number(5)));
    }

    @Test
    void nonStandardShapesStandardize() {
        // (1,1) standardizes to the plain base 10 and (1,2) to the exact 10^10: comparison runs
        // on the standardized shapes, so the pair orders as 10 < 10^10.
        assertEquals(-1, OcGggHyperOperationNumbers.compare(hyper(1, 1), hyper(1, 2)));
        var standardized = OcGggHyperOperationNumbers.standardize(hyper(1, 1));
        assertTrue(standardized.asBigIntegerNumber().isPresent());
        assertEquals(BigInteger.TEN, standardized.asBigIntegerNumber().orElseThrow().getBigInteger());
    }
}
