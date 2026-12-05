package io.github.sob1234509876.oc.googology;

import io.github.sob1234509876.oc.googology.internal.bms.OcGggBmsMatrix;
import io.github.sob1234509876.oc.googology.internal.bms.OcGggBmsOrdinal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OcGggBmsOrdinalExpansionTest {

    private static OcGggBmsOrdinal bms(String text) {
        return OcGggBmsOrdinal.of(OcGggBmsMatrix.parse(text));
    }

    // The FS convention under test: getFsElement(n) is the reference's S[n], zero-based, S[0] = G.
    private static String fs(OcGggBmsOrdinal base, int index) {
        return base.getFsElement(index).orElseThrow().toString();
    }

    @Test
    @DisplayName("BMS 算例一：末列全零没有坏根，是后继")
    void exampleOneSuccessor() {
        OcGggBmsOrdinal exampleOne = bms("(0,0,0)(1,1,1)(2,2,1)(3,2,0)(0,0,0)");
        assertTrue(exampleOne.isSuccessor());
        assertFalse(exampleOne.isZero());
        // 后继没有基本列。
        assertEquals(Optional.empty(), exampleOne.getFsElement(0));
        assertEquals(Optional.empty(), exampleOne.getFsElement(3));
        // 前驱是去掉末列。
        assertEquals(bms("(0,0,0)(1,1,1)(2,2,1)(3,2,0)"), exampleOne.getPredecessor());
        // 前驱不再是后继：末列 (3,2) 是极限情形，getPredecessor 报告 null。
        assertNull(exampleOne.getPredecessor().getPredecessor());
        // 前驱追加 (0) 回到原式。
        OcGggBmsOrdinal predecessor = (OcGggBmsOrdinal) exampleOne.getPredecessor();
        assertEquals(exampleOne, OcGggBmsOrdinal.of(predecessor.matrix().appendColumn(0)));
    }

    @Test
    @DisplayName("BMS 算例二：G、B 与 Δ=(3,0,0)，没有祖先例外")
    void exampleTwoExpansion() {
        OcGggBmsOrdinal exampleTwo = bms("(0,0,0)(1,1,1)(2,2,2)(3,3,3)(4,2,0)");
        assertEquals("(0)", fs(exampleTwo, 0));
        // S[1] 是 G ~ B。
        assertEquals(bms("(0,0,0)(1,1,1)(2,2,2)(3,3,3)"), exampleTwo.getFsElement(1).orElseThrow());
        // S[2] 增加 B_1。
        assertEquals(bms("(0,0,0)(1,1,1)(2,2,2)(3,3,3)(4,1,1)(5,2,2)(6,3,3)"),
                exampleTwo.getFsElement(2).orElseThrow());
        // S[3] 再增加 B_2。
        assertEquals(bms("(0,0,0)(1,1,1)(2,2,2)(3,3,3)(4,1,1)(5,2,2)(6,3,3)(7,1,1)(8,2,2)(9,3,3)"),
                exampleTwo.getFsElement(3).orElseThrow());
    }

    @Test
    @DisplayName("BMS 算例三：G 为空，祖先例外的 0 不加 Δ")
    void exampleThreeAncestorException() {
        OcGggBmsOrdinal exampleThree = bms("(0,0,0,0)(1,1,1,1)(2,2,2,1)(3,3,1,1)(4,2,0,0)(5,1,1,1)(6,2,2,1)(7,3,1,1)");
        // S[0] = G = 空矩阵。
        assertEquals("()", fs(exampleThree, 0));
        // S[1] 是坏部 B 本身（前 7 列原样）。
        assertEquals(bms("(0,0,0,0)(1,1,1,1)(2,2,2,1)(3,3,1,1)(4,2,0,0)(5,1,1,1)(6,2,2,1)"),
                exampleThree.getFsElement(1).orElseThrow());
        // S[2] 增加 B_1：第 4 列行 2、3 的祖先链不经过坏根，(11,5,0,0) 不加 Δ。
        assertEquals(bms("(0,0,0,0)(1,1,1,1)(2,2,2,1)(3,3,1,1)(4,2,0,0)(5,1,1,1)(6,2,2,1)"
                        + "(7,3,1,0)(8,4,2,1)(9,5,3,1)(10,6,2,1)(11,5,0,0)(12,4,2,1)(13,5,3,1)"),
                exampleThree.getFsElement(2).orElseThrow());
        // S[3] 再增加 B_2。
        assertEquals(bms("(0,0,0,0)(1,1,1,1)(2,2,2,1)(3,3,1,1)(4,2,0,0)(5,1,1,1)(6,2,2,1)"
                        + "(7,3,1,0)(8,4,2,1)(9,5,3,1)(10,6,2,1)(11,5,0,0)(12,4,2,1)(13,5,3,1)"
                        + "(14,6,2,0)(15,7,3,1)(16,8,4,1)(17,9,3,1)(18,8,0,0)(19,7,3,1)(20,8,4,1)"),
                exampleThree.getFsElement(3).orElseThrow());
        // 祖先例外逐列验证：B_1 的第五列是 (11,5) 而不是 (11,5,1)。
        OcGggBmsOrdinal secondElement = (OcGggBmsOrdinal) exampleThree.getFsElement(2).orElseThrow();
        assertEquals(List.of(11, 5), secondElement.matrix().columns().get(11));
    }

    @Test
    @DisplayName("推导：(0)(1)=ω 的 S[n] = n，即 ω[n] = n")
    void omegaSequence() {
        OcGggBmsOrdinal omega = bms("(0)(1)");
        assertEquals("()", fs(omega, 0));
        assertEquals("(0)", fs(omega, 1));
        assertEquals("(0)(0)", fs(omega, 2));
        assertEquals("(0)(0)(0)", fs(omega, 3));
        // ω[2] 与 2 的 BMS 写法是同一个序数。
        assertEquals(0, omega.getFsElement(2).orElseThrow().compareTo(bms("(0)(0)")));
    }

    @Test
    @DisplayName("推导：ω²、ε₀、ε_ω 的基本列")
    void derivedSequences() {
        OcGggBmsOrdinal omegaSquared = bms("(0)(1)(1)");
        assertEquals("()", fs(omegaSquared, 0));
        assertEquals(bms("(0)(1)"), omegaSquared.getFsElement(1).orElseThrow());
        assertEquals(bms("(0)(1)(0)(1)"), omegaSquared.getFsElement(2).orElseThrow());
        assertEquals(bms("(0)(1)(0)(1)(0)(1)"), omegaSquared.getFsElement(3).orElseThrow());

        OcGggBmsOrdinal epsilonZero = bms("(0)(1,1)");
        assertEquals("()", fs(epsilonZero, 0));
        assertEquals(bms("(0)"), epsilonZero.getFsElement(1).orElseThrow());
        assertEquals(bms("(0)(1)"), epsilonZero.getFsElement(2).orElseThrow());
        assertEquals(bms("(0)(1)(2)"), epsilonZero.getFsElement(3).orElseThrow());
        assertEquals(bms("(0)(1)(2)(3)"), epsilonZero.getFsElement(4).orElseThrow());

        OcGggBmsOrdinal epsilonOmega = bms("(0)(1,1)(2)");
        assertEquals(bms("(0)"), epsilonOmega.getFsElement(0).orElseThrow());
        assertEquals(bms("(0)(1,1)"), epsilonOmega.getFsElement(1).orElseThrow());
        assertEquals(bms("(0)(1,1)(1,1)"), epsilonOmega.getFsElement(2).orElseThrow());
        assertEquals(bms("(0)(1,1)(1,1)(1,1)"), epsilonOmega.getFsElement(3).orElseThrow());
    }

    @Test
    @DisplayName("FS 一致性：S 严格大于每个 S[n]，且 S[n] 严格递增")
    void expansionConsistency() {
        List<OcGggBmsOrdinal> standard = List.of(
                bms("(0)(1)"),
                bms("(0)(1)(1)"),
                bms("(0)(1)(2)"),
                bms("(0)(1,1)"),
                bms("(0)(1,1)(1,1)"),
                bms("(0)(1,1)(2)"),
                bms("(0)(1,1)(2,1)"),
                bms("(0)(1,1,1)"),
                bms("(0)(1,1,1)(2,1)"),
                bms("(0)(1,1,1)(2,1,1)"),
                bms("(0)(1,1,1)(2,2,1)"),
                bms("(0)(1,1,1)(2,2,2)"),
                bms("(0)(1,1,1)(2,2,2)(3,3,3)"),
                bms("(0)(1,1)(2,2)"),
                bms("(0)(1,1,1)(2,2,2)(3,3,3)(4,2)"),
                bms("(0,0,0,0)(1,1,1,1)(2,2,2,1)(3,3,1,1)(4,2,0,0)(5,1,1,1)(6,2,2,1)(7,3,1,1)"));
        boolean allPresent = true;
        boolean allBelow = true;
        boolean allIncreasing = true;
        boolean allZeroBased = true;
        boolean allClosed = true;
        int expanded = 0;
        for (OcGggBmsOrdinal base : standard) {
            List<OcGggBmsOrdinal> sequence = new java.util.ArrayList<>();
            for (int index = 0; index < 5; index++) {
                Optional<OcGggBmsOrdinal> element = base.getFsElement(index).map(OcGggBmsOrdinal.class::cast);
                if (element.isEmpty()) {
                    allPresent = false;
                    break;
                }
                sequence.add(element.get());
                expanded++;
            }
            for (OcGggBmsOrdinal element : sequence) {
                allBelow &= element.compareTo(base) < 0;
                if (!element.isEmpty()) {
                    // 展开结果仍是零基规范形（首列全零）。
                    for (int value : element.matrix().columns().get(0)) {
                        allZeroBased &= value == 0;
                    }
                }
                // 闭包：极限元素仍是本记号能继续展开的式子。
                if (!element.isEmpty() && !element.isZero() && !element.isSuccessor()) {
                    allClosed &= element.getFsElement(0).isPresent();
                }
            }
            for (int index = 1; index < sequence.size(); index++) {
                allIncreasing &= sequence.get(index - 1).compareTo(sequence.get(index)) < 0;
            }
        }
        assertTrue(allPresent && expanded == standard.size() * 5);
        assertTrue(allBelow);
        assertTrue(allIncreasing);
        assertTrue(allZeroBased);
        assertTrue(allClosed);
    }
}
