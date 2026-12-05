package io.github.sob1234509876.oc.googology;

import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggHyperOperationNumber;
import io.github.sob1234509876.oc.googology.api.OcGggNaturalNumber;
import io.github.sob1234509876.oc.googology.api.OcGggOrdinal;
import io.github.sob1234509876.oc.googology.internal.OcGggHyperOperationNumbers;


import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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

    private static OcGggNaturalNumber number(long value) {
        return OcGggBigIntegerNumber.of(BigInteger.valueOf(value));
    }

    private static OcGggHyperOperationNumber hyper(long level, long height) {
        return OcGggHyperOperationNumbers.of(ordinal(level), number(height));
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
    void nonStandardShapesAreRejected() {
        // A height of 1 at level 1 breaks the standard form threshold of 3.
        assertThrows(ArithmeticException.class, () -> OcGggHyperOperationNumbers.compare(hyper(1, 1), hyper(1, 2)));
        assertThrows(UnsupportedOperationException.class, () -> OcGggHyperOperationNumbers.standardize(hyper(1, 1)));
    }
}
