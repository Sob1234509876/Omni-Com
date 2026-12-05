package io.github.sob1234509876.oc.googology;

import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggHyperOperationNumber;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggOrdinal;
import io.github.sob1234509876.oc.googology.internal.OcGggDefaultOrdinal;
import io.github.sob1234509876.oc.googology.internal.OcGggHyperOperationNumbers;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Smoke suite for the Z-domain arithmetic: sign handling, the floor grid at the 10^1000 exact
// boundary, tower absorption, and every documented throw. Results are asserted through compareTo
// against expected standard forms so identity caching never leaks into the verdicts.
class OcGggIntegerArithmeticTest {

    private static OcGggOrdinal ordinal(long value) {
        return OcGggDefaultOrdinal.of(value);
    }

    private static OcGggIntegerNumber number(long value) {
        return OcGggBigIntegerNumber.of(BigInteger.valueOf(value));
    }

    private static OcGggIntegerNumber number(BigInteger value) {
        return OcGggBigIntegerNumber.of(value);
    }

    private static OcGggHyperOperationNumber hyper(long level, long height) {
        return OcGggHyperOperationNumbers.of(ordinal(level), number(height));
    }

    private static OcGggHyperOperationNumber negativeHyper(long level, long height) {
        return OcGggHyperOperationNumbers.of(ordinal(level), number(height), true);
    }

    private static void assertExactValue(OcGggIntegerNumber value, long expected) {
        assertExactValue(value, BigInteger.valueOf(expected));
    }

    private static void assertExactValue(OcGggIntegerNumber value, BigInteger expected) {
        var exact = value.asBigIntegerNumber().map(OcGggBigIntegerNumber::getBigInteger);
        assertTrue(exact.isPresent(), () -> "expected an exact value, got " + value);
        assertEquals(0, exact.get().compareTo(expected), () -> "got " + exact.get() + " vs " + expected);
    }

    // ---------------------------------------------------------------- add

    @Test
    void addExactValuesTruly() {
        assertExactValue(number(2).add(number(3)), 5);
        assertExactValue(number(5).add(number(-8)), -3);
        assertTrue(number(5).add(number(-8)).isNegative());
        assertTrue(number(-4).add(number(-6)).isNegative());
        assertExactValue(number(-4).add(number(-6)), -10);
    }

    @Test
    void addOverflowFloorsOntoTheGrid() {
        // 10^1000 + 10^1000 = 2 x 10^1000: digits 1001, so the floor grid is 10^1000, the
        // standard level-0 tower (0, 1000).
        var limit = number(OcGggIntegerNumber.BIG_INT_LIMIT);
        var result = limit.add(limit);
        assertEquals(0, result.compareTo(hyper(0, 1000)));
        assertFalse(result.isNegative());
    }

    @Test
    void addAbsorbsExactIntoTower() {
        var result = hyper(1, 3).add(number(5));
        assertEquals(0, result.compareTo(hyper(1, 3)));
        assertTrue(result.isPositive());
    }

    @Test
    void addOppositeSignsKeepTheLargerSide() {
        var result = negativeHyper(1, 5).add(hyper(1, 3));
        assertEquals(0, result.compareTo(negativeHyper(1, 5)));
        assertTrue(result.isNegative());
        var opposite = negativeHyper(1, 3).add(hyper(1, 5));
        assertEquals(0, opposite.compareTo(hyper(1, 5)));
        assertTrue(opposite.isPositive());
    }

    @Test
    void addEqualOppositesAnnihilate() {
        assertTrue(hyper(1, 3).add(negativeHyper(1, 3)).isZero());
        assertTrue(number(7).add(number(-7)).isZero());
    }

    @Test
    void exactDomainHoldsSignedMagnitudesWithoutBound() {
        // |v| <= 10^1000 stays standard, but the exact domain itself is unbounded in both
        // directions: a negative magnitude beyond 10^1000 must still be representable.
        var beyond = number(OcGggIntegerNumber.BIG_INT_LIMIT.negate().subtract(BigInteger.ONE));
        assertTrue(beyond.isNegative());
        assertExactValue(beyond, OcGggIntegerNumber.BIG_INT_LIMIT.negate().subtract(BigInteger.ONE));
        var limit = number(OcGggIntegerNumber.BIG_INT_LIMIT);
        assertTrue(limit.isPositive());
        assertFalse(limit.isNegative());
    }

    // ---------------------------------------------------------------- subtract

    @Test
    void subtractCoversTheWholeDomain() {
        assertExactValue(number(3).subtract(number(10)), -7);
        assertTrue(number(3).subtract(number(10)).isNegative());
        assertExactValue(number(-5).subtract(number(-12)), 7);
    }

    @Test
    void subtractTowerFromItselfIsZero() {
        assertTrue(hyper(1, 3).subtract(hyper(1, 3)).isZero());
        assertTrue(hyper(1, 3).subtract(number(5)).compareTo(hyper(1, 3)) == 0);
        // 0 - tower = negative tower.
        var result = number(0).subtract(hyper(1, 3));
        assertEquals(0, result.compareTo(negativeHyper(1, 3)));
        assertTrue(result.isNegative());
    }

    @Test
    void subtractNegativeResultFloorsOntoTheGridWithItsSign() {
        // -(10^1000) - 1 = -(10^1000 + 1): digits 1001, grid 10^1000, sign negative.
        var result = number(OcGggIntegerNumber.BIG_INT_LIMIT.negate()).subtract(number(1));
        assertEquals(0, result.compareTo(negativeHyper(0, 1000)));
        assertTrue(result.isNegative());
    }

    // ---------------------------------------------------------------- multiply

    @Test
    void multiplySignXor() {
        assertExactValue(number(6).multiply(number(-7)), -42);
        assertTrue(number(6).multiply(number(-7)).isNegative());
        assertExactValue(number(-6).multiply(number(-7)), 42);
        assertTrue(number(-6).multiply(number(-7)).isPositive());
        assertTrue(number(6).multiply(number(0)).isZero());
    }

    @Test
    void multiplyBeyondTheDomainGridsByDigits() {
        // 10^600 * 10^600 = 10^1200: digits 1201, floor grid height 1200.
        var a = number(BigInteger.TEN.pow(600));
        assertEquals(0, a.multiply(a).compareTo(hyper(0, 1200)), () -> "got " + a.multiply(a));
    }

    @Test
    void multiplyTowerAbsorbsExact() {
        assertEquals(0, hyper(1, 3).multiply(number(2)).compareTo(hyper(1, 3)));
        // level 0 towers gain the multiplier's digits minus one: 10^1000 * 10 = 10^1001.
        assertEquals(0, hyper(0, 1000).multiply(number(10)).compareTo(hyper(0, 1001)));
    }

    @Test
    void multiplyHeightTwoDemotes() {
        // 10{1}2 = 10^10, so 10^10 * 10 = 10^11, which stays inside the exact domain.
        assertExactValue(hyper(1, 2).multiply(number(10)), BigInteger.TEN.pow(11));
    }

    @Test
    void multiplyDeeperTowerRoutesThroughLogSpace() {
        // 10{2}2 demotes to 10{1}10, which absorbs the exact multiplier.
        assertEquals(0, hyper(2, 2).multiply(number(7)).compareTo(hyper(1, 10)), () -> "got " + hyper(2, 2).multiply(number(7)));
    }

    @Test
    void multiplyNegativeTowerFlipsTheSign() {
        assertTrue(hyper(1, 3).multiply(number(-2)).isNegative());
        assertEquals(0, hyper(1, 3).multiply(number(-2)).compareTo(negativeHyper(1, 3)));
    }

    // ---------------------------------------------------------------- divide

    @Test
    void divideByZeroThrows() {
        assertThrows(ArithmeticException.class, () -> number(1).divide(number(0)));
        assertThrows(ArithmeticException.class, () -> hyper(1, 3).divide(number(0)));
    }

    @Test
    void divideTruncatesTowardZero() {
        // -7 / 2 = -3 (truncation toward zero; a floor reading would give -4).
        assertExactValue(number(-7).divide(number(2)), -3);
        assertTrue(number(-7).divide(number(2)).isNegative());
        assertExactValue(number(7).divide(number(-2)), -3);
        assertExactValue(number(-7).divide(number(-2)), 3);
        assertExactValue(number(7).divide(number(2)), 3);
    }

    @Test
    void dividePowerOfTenShiftsTheHeight() {
        // 10^1500 / 10 = 10^1499 exactly on the grid.
        assertEquals(0, hyper(0, 1500).divide(number(10)).compareTo(hyper(0, 1499)));
        // 10^1000 / 10^3 = 10^997: under the tower threshold, so it stays exact.
        assertExactValue(hyper(0, 1000).divide(number(1000)), BigInteger.TEN.pow(997));
    }

    @Test
    void divideByLargeExactKeepsTheDividendHeight() {
        // 10^1000 / 7: log10(7) floors to 0, so c = 1000 - 0 and the quotient stays 10^1000.
        assertExactValue(hyper(0, 1000).divide(number(7)), BigInteger.TEN.pow(1000));
    }

    @Test
    void divideLevelZeroTowersSubtractHeights() {
        // 10^1500 / 10^500 = 10^1000 exactly: the log-space quotient is sharper than the old
        // absorption, which kept the whole dividend.
        assertExactValue(hyper(0, 1500).divide(hyper(0, 500)), BigInteger.TEN.pow(1000));
        // 10^1500 / 10^1200 = 10^300, which lands back inside the exact domain.
        assertExactValue(hyper(0, 1500).divide(hyper(0, 1200)), BigInteger.TEN.pow(300));
    }

    @Test
    void divideSmallTowerMaterialises() {
        // 10{1}2 = 10^10: 10^10 / 10 = 10^9, exact in the integer domain.
        assertExactValue(hyper(1, 2).divide(number(10)), BigInteger.TEN.pow(9));
    }

    @Test
    void divideQuotientUnderOneIsZero() {
        assertTrue(number(5).divide(hyper(1, 3)).isZero());
        // Tower divided by a taller tower truncates to 0; equal towers give exactly 1.
        assertTrue(hyper(1, 3).divide(hyper(1, 5)).isZero());
        assertExactValue(hyper(1, 4).divide(hyper(1, 4)), 1);
        // Shorter tower divided by taller magnitude keeps the dividend (grid absorption).
        assertEquals(0, hyper(1, 5).divide(hyper(1, 3)).compareTo(hyper(1, 5)));
    }

    @Test
    void divideNegativeSigns() {
        assertTrue(hyper(1, 3).divide(number(-2)).isNegative());
        assertEquals(0, hyper(1, 3).divide(number(-2)).compareTo(negativeHyper(1, 3)));
        assertEquals(0, negativeHyper(1, 3).divide(number(-2)).compareTo(hyper(1, 3)));
    }

    // ---------------------------------------------------------------- power

    @Test
    void powerRejectsInvalidExponents() {
        assertThrows(ArithmeticException.class, () -> number(2).power(number(-3)));
        assertThrows(ArithmeticException.class, () -> number(2).power(hyper(1, 3)));
    }

    @Test
    void powerZeroExponentAndZeroBase() {
        assertExactValue(number(12345).power(number(0)), 1);
        assertExactValue(hyper(1, 3).power(number(0)), 1);
        assertExactValue(number(0).power(number(5)), 0);
        assertThrows(ArithmeticException.class, () -> number(0).power(number(0)));
        // 1 to any power is 1, even with a tower exponent shape.
        assertExactValue(number(1).power(hyper(1, 3)), 1);
    }

    @Test
    void powerSignFollowsParity() {
        assertExactValue(number(-3).power(number(3)), -27);
        assertExactValue(number(-3).power(number(2)), 9);
        assertExactValue(number(-2).power(number(9)), -512);
    }

    @Test
    void powerOfTenStaysExactInsideTheDomain() {
        // (10^300)^2 = 10^600, comfortably exact.
        var base = number(BigInteger.TEN.pow(300));
        assertExactValue(base.power(number(2)), BigInteger.TEN.pow(600));
    }

    @Test
    void powerOfTenGridsBeyondTheDomain() {
        // (10^600)^2 = 10^1200: level-0 tower with height 600 * 2.
        var base = number(BigInteger.TEN.pow(600));
        assertEquals(0, base.power(number(2)).compareTo(hyper(0, 1200)));
    }

    @Test
    void powerNonPowerBasesGridToo() {
        // 9^2105 ≈ 10^2008.7: exact power computed and grid-fitted to 10^2008.
        var result = number(9).power(number(2105));
        assertEquals(0, result.compareTo(hyper(0, 2008)));
    }

    @Test
    void powerTowersScaleOrAbsorb() {
        // (10^1000)^3 = 10^3000: the height scales by the exponent.
        assertEquals(0, hyper(0, 1000).power(number(3)).compareTo(hyper(0, 3000)));
        // Level >= 1 towers absorb.
        assertEquals(0, hyper(1, 3).power(number(7)).compareTo(hyper(1, 3)));
    }

    @Test
    void hyperPowerTowerRulesAbsorbTwoLevelsUp() {
        // 10^(10^^H) = 10^^(H+1), exact: dividing a stepped tower by 1 round-trips through it.
        assertEquals(0, hyper(1, 11).divide(number(1)).compareTo(hyper(1, 11)));
        // 10^(10^^^3) = 10^^^3 and 10^(10{3}5) = 10{3}5: the +1 lands below the tower's own
        // scale, so the exponent absorbs (owner's rules 10^10^^^n = 10^^^n, 10^10{a}b = 10{a}b).
        assertEquals(0, hyper(2, 3).divide(number(1)).compareTo(hyper(2, 3)));
        assertEquals(0, hyper(3, 5).divide(number(1)).compareTo(hyper(3, 5)));
        // Multiply and divide absorb across the level: a{L}b with a, b on the same >= 3 tower
        // stays that tower.
        assertEquals(0, hyper(3, 5).multiply(hyper(3, 3)).compareTo(hyper(3, 5)));
        assertEquals(0, hyper(3, 5).divide(hyper(3, 3)).compareTo(hyper(3, 5)));
    }

    @Test
    void powerNegativeTowerParity() {
        assertEquals(0, negativeHyper(1, 3).power(number(2)).compareTo(hyper(1, 3)));
        assertEquals(0, negativeHyper(1, 3).power(number(3)).compareTo(negativeHyper(1, 3)));
    }

    // ---------------------------------------------------------------- log

    @Test
    void logExactValuesCountDigits() {
        assertExactValue(number(10).log(number(12345)), 4);
        assertExactValue(number(10).log(number(1)), 0);
        assertExactValue(number(10).log(number(BigInteger.TEN.pow(600))), 600);
    }

    @Test
    void logOfLevelZeroTowerIsExactlyTheHeight() {
        assertExactValue(number(10).log(hyper(0, 1500)), 1500);
    }

    @Test
    void logDemotesTowers() {
        assertEquals(0, number(10).log(hyper(1, 5)).compareTo(hyper(1, 4)));
        // Level >= 2: the height-scale -1 is invisible on the grid, so the log is the tower itself.
        assertEquals(0, number(10).log(hyper(2, 5)).compareTo(hyper(2, 5)));
        // 10{1}3 = 10^10^10 demotes to 10{1}2 = 10^10, which is non-standard and standardizes to its
        // exact value.
        assertExactValue(number(10).log(hyper(1, 3)), BigInteger.TEN.pow(10));
        assertExactValue(number(10).log(hyper(1, 2)), 10);
    }

    @Test
    void log10FollowsTheOwnerSpec() {
        // Level 1 steps one height down: 10^^4 -> 10^^3, and 10^^1 = 10 -> 1.
        assertEquals(0, number(10).log(hyper(1, 4)).compareTo(hyper(1, 3)));
        assertExactValue(number(10).log(hyper(1, 1)), 1);
        // 10^^^2 = 10^^10 -> 10^^9: the one exact step at level 2, reached through the standardization chain.
        assertEquals(0, number(10).log(hyper(2, 2)).compareTo(hyper(1, 9)));
        // 10^^^3 and every level >= 3 tower answer themselves; 10{3}2 logs to its standard
        // shape 10{2}10, the same value.
        assertEquals(0, number(10).log(hyper(2, 3)).compareTo(hyper(2, 3)));
        assertEquals(0, number(10).log(hyper(3, 2)).compareTo(hyper(2, 10)));
        assertEquals(0, number(10).log(hyper(3, 5)).compareTo(hyper(3, 5)));
        assertEquals(0, number(10).log(hyper(2, 10)).compareTo(hyper(2, 10)));
    }

    @Test
    void logRejectsInvalidReceiversAndNumbers() {
        assertThrows(ArithmeticException.class, () -> number(10).log(number(0)));
        assertThrows(ArithmeticException.class, () -> number(10).log(number(-3)));
        assertThrows(ArithmeticException.class, () -> number(1).log(number(10)));
        assertThrows(ArithmeticException.class, () -> number(0).log(number(10)));
        assertThrows(ArithmeticException.class, () -> number(-5).log(number(10)));
        assertThrows(ArithmeticException.class, () -> hyper(1, 3).log(number(10)));
    }

    @Test
    void logChangesBaseThroughTheLog10Ratio() {
        // log_2(8) = 3, log_2(1024) = 10, log_3(81) = 4: exact integer ratios survive the scaling.
        assertExactValue(number(2).log(number(8)), 3);
        assertExactValue(number(2).log(number(1024)), 10);
        assertExactValue(number(3).log(number(81)), 4);
        // log_2(100) = 6.64 floors to 6, log_2(1) = 0.
        assertExactValue(number(2).log(number(100)), 6);
        assertExactValue(number(2).log(number(1)), 0);
        // log_2(10{1}3) = log10(10{1}3) / log10(2) = 10^10 / 0.301: the scaled ratio lands exact
        // and sits between 3 and 4 times 10^10.
        var ratio = number(2).log(hyper(1, 3));
        assertTrue(ratio.asBigIntegerNumber().isPresent());
        var value = ratio.asBigIntegerNumber().orElseThrow().getBigInteger();
        assertTrue(value.compareTo(BigInteger.TEN.pow(10).multiply(BigInteger.valueOf(3))) > 0);
        assertTrue(value.compareTo(BigInteger.TEN.pow(10).multiply(BigInteger.valueOf(4))) < 0);
        // A tower-shaped log10 absorbs the exact-scale denominator: log_2(10{1}5) = 10{1}4.
        assertEquals(0, number(2).log(hyper(1, 5)).compareTo(hyper(1, 4)));
    }

    // ---------------------------------------------------------------- hyperPower

    @Test
    void hyperPowerLevelZeroSpansExactAndTower() {
        assertExactValue(number(10).hyperPower(ordinal(0), number(500)), BigInteger.TEN.pow(500));
        // 10^1000 sits on the exact boundary and stays exact.
        assertExactValue(number(10).hyperPower(ordinal(0), number(1000)), OcGggIntegerNumber.BIG_INT_LIMIT);
        assertEquals(0, number(10).hyperPower(ordinal(0), number(1200)).compareTo(hyper(0, 1200)));
        assertExactValue(number(10).hyperPower(ordinal(0), number(0)), 1);
    }

    @Test
    void hyperPowerLevelOneBuildsStandardTowers() {
        assertEquals(0, number(10).hyperPower(ordinal(1), number(3)).compareTo(hyper(1, 3)));
        assertEquals(0, hyper(1, 3).hyperPower(ordinal(1), number(5)).compareTo(hyper(1, 5)));
    }

    @Test
    void hyperPowerRejectsUnrepresentableResults() {
        // (1, 2) is below the level-1 standard threshold of 3.
        assertThrows(ArithmeticException.class, () -> number(10).hyperPower(ordinal(1), number(2)));
        // A tower height cannot nest into a level-0 result.
        assertThrows(ArithmeticException.class, () -> number(10).hyperPower(ordinal(0), hyper(1, 3)));
    }

    // ---------------------------------------------------------------- hyperLog

    @Test
    void hyperLogRoundTripsHyperPower() {
        var x = number(10).hyperPower(ordinal(1), number(7));
        assertExactValue(x.hyperLog(ordinal(1)), 7);
        var levelZero = number(10).hyperPower(ordinal(0), number(1500));
        assertExactValue(levelZero.hyperLog(ordinal(0)), 1500);
    }

    @Test
    void hyperLogFollowsTheSlogSpec() {
        // slog(10, a, 10{a}n) = n: the same-level round trip answers the height itself.
        assertExactValue(hyper(1, 5).hyperLog(ordinal(1)), 5);
        assertExactValue(hyper(2, 7).hyperLog(ordinal(2)), 7);
        // slog(10, a, 10{a+1}2) = 10: 10{a+1}2 = 10{a}10, and 10{3}2 folds to 10{2}10 first.
        assertExactValue(hyper(2, 2).hyperLog(ordinal(1)), 10);
        assertExactValue(hyper(3, 2).hyperLog(ordinal(2)), 10);
        // slog(10, a, 10{a+1}b) = 10{a+1}(b - 1): the exact stepped tower.
        assertEquals(0, hyper(2, 5).hyperLog(ordinal(1)).compareTo(hyper(2, 4)));
        assertEquals(0, hyper(3, 5).hyperLog(ordinal(2)).compareTo(hyper(3, 4)));
        // slog(10, a, 10{a+2}b) = itself: the height-scale -1 is invisible on the grid.
        assertEquals(0, hyper(3, 5).hyperLog(ordinal(1)).compareTo(hyper(3, 5)));
        assertEquals(0, hyper(4, 3).hyperLog(ordinal(2)).compareTo(hyper(4, 3)));
        // Below the level: 10^^5 sits between f_2(1) = 10 and f_2(2) = 10^^10, so the floor is 1.
        assertExactValue(hyper(1, 5).hyperLog(ordinal(2)), 1);
        // The peel f_L^-1(f_{L-1}(H)) = 1 + f_L^-1(H): 10^^15 = f_1(15) with hyperLog(15, 2) = 1,
        // and 10^^(10^^15) peels twice: 2 + hyperLog(15, 2) = 3.
        assertExactValue(hyper(1, 15).hyperLog(ordinal(2)), 2);
        var peeled = OcGggHyperOperationNumbers.of(ordinal(1), hyper(1, 15));
        assertExactValue(peeled.hyperLog(ordinal(2)), 3);
    }

    @Test
    void hyperLogExactReceiversResolveSmallFloors() {
        assertExactValue(number(12345).hyperLog(ordinal(0)), 4);
        assertExactValue(number(5).hyperLog(ordinal(1)), 0);
        assertExactValue(number(12345).hyperLog(ordinal(1)), 1);
        assertExactValue(number(BigInteger.TEN.pow(10)).hyperLog(ordinal(1)), 2);
        assertExactValue(number(12345).hyperLog(ordinal(3)), 1);
    }

    @Test
    void hyperLogRejectsNonPositiveReceivers() {
        assertThrows(ArithmeticException.class, () -> number(0).hyperLog(ordinal(1)));
        assertThrows(ArithmeticException.class, () -> number(-3).hyperLog(ordinal(1)));
        assertThrows(ArithmeticException.class, () -> negativeHyper(1, 3).hyperLog(ordinal(1)));
    }

    // ---------------------------------------------------------------- general-base slog

    @Test
    void generalBaseSlogShiftsByTheBaseHeight() {
        // slog(a, L, a) = 1: the base is the height-1 tower, exact or tower shaped.
        assertExactValue(number(7).hyperLog(number(7), ordinal(1)), 1);
        assertEquals(0, hyper(1, 5).hyperLog(hyper(1, 5), ordinal(2)).compareTo(number(1)));
        // slog(a, L, 1) = 0, values under the base answer 0, and the degenerate bases 0 and 1
        // (whose towers never leave the unit) answer 0 everywhere.
        assertExactValue(number(1).hyperLog(number(7), ordinal(1)), 0);
        assertExactValue(number(5).hyperLog(number(7), ordinal(1)), 0);
        assertExactValue(number(3).hyperLog(number(1), ordinal(1)), 0);
        assertExactValue(number(3).hyperLog(number(0), ordinal(1)), 0);
        // The base shift slog(a, L, c) = slog(10, L, c) - slog(10, L, a) + 1: base 10 is the
        // identity. Exact-scale receivers walk the base's own ladder instead, so the small-base
        // layers are not quantized away: the 2-ladder is 1, 2, 4, 16, 65536, 10^19728, ...
        assertExactValue(number(10).hyperLog(number(2), ordinal(1)), 2);
        assertExactValue(number(16).hyperLog(number(2), ordinal(1)), 3);
        assertExactValue(number(65536).hyperLog(number(2), ordinal(1)), 4);
        assertExactValue(number(BigInteger.TEN.pow(10)).hyperLog(number(2), ordinal(1)), 4);
        assertExactValue(number(BigInteger.TEN.pow(500)).hyperLog(number(2), ordinal(1)), 4);
        assertEquals(0, hyper(2, 5).hyperLog(number(10), ordinal(1)).compareTo(hyper(2, 4)));
        assertEquals(0, hyper(1, 7).hyperLog(number(10), ordinal(1)).compareTo(number(7)));
        // Level 0 is the multiplicative regime: slog(2, 0, 8) = log_2(8) = 3 through the
        // scaled base-change log.
        assertExactValue(number(8).hyperLog(number(2), ordinal(0)), 3);
    }
}
