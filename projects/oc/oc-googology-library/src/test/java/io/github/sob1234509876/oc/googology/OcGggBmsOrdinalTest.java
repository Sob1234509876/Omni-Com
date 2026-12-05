package io.github.sob1234509876.oc.googology;

import io.github.sob1234509876.oc.googology.internal.OcGggDefaultOrdinal;
import io.github.sob1234509876.oc.googology.internal.bms.OcGggBmsMatrix;
import io.github.sob1234509876.oc.googology.internal.bms.OcGggBmsOrdinal;
import io.github.sob1234509876.oc.googology.internal.bms.OcGggNonRecursiveBms;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OcGggBmsOrdinalTest {

    private static OcGggBmsOrdinal bms(String text) {
        return OcGggBmsOrdinal.of(OcGggBmsMatrix.parse(text));
    }

    @Test
    @DisplayName("零与标准式检测：首列必须全零，空矩阵是 0")
    void zeroBaseAndStandardForm() {
        assertThrows(IllegalArgumentException.class, () -> OcGggBmsOrdinal.of(new int[][]{{1}, {2}}));
        // 深层标准式条件不由本类判定：首列为零的矩阵会被接受，标准性由调用方保证。
        assertEquals(3, OcGggBmsOrdinal.of(new int[][]{{0}, {1, 1}, {3}}).length());
        OcGggBmsOrdinal zero = OcGggBmsOrdinal.of(new int[0][]);
        assertTrue(zero.isZero() && zero.isEmpty());
        assertEquals("()", zero.toString());
        // 序数工厂对 int[][] 走宽松规范化：列末 0 被折叠而不是拒绝（严格拒绝属于矩阵工厂）。
        assertEquals(bms("(0)(1)"), OcGggBmsOrdinal.of(new int[][]{{0}, {1, 0}}));
        assertEquals(bms("(0)(1)"), OcGggBmsOrdinal.of(OcGggBmsMatrix.parse("(0)(1,0)")));
    }

    @Test
    @DisplayName("后继与前驱：规范形下后继步追加 (0)")
    void successorAndPredecessor() {
        OcGggBmsOrdinal zero = OcGggBmsOrdinal.of(new int[0][]);
        OcGggBmsOrdinal omega = bms("(0)(1)");
        assertFalse(omega.isSuccessor());
        assertNull(omega.getPredecessor());
        // 极限语义：非零、非后继、也非有限。
        assertFalse(omega.isZero());
        assertFalse(omega.isFinite());
        // (0)(1)(0) 是 ω 的后继，前驱是 (0)(1)。
        OcGggBmsOrdinal successor = bms("(0)(1)(0)");
        assertTrue(successor.isSuccessor());
        assertEquals(omega, successor.getPredecessor());
        // (0)(0) 是 2，也是后继，前驱是 (0)。
        OcGggBmsOrdinal two = bms("(0)(0)");
        assertTrue(two.isSuccessor());
        assertEquals(bms("(0)"), two.getPredecessor());
        // (0) 是 1，是后继，前驱是 0。
        OcGggBmsOrdinal one = bms("(0)");
        assertTrue(one.isSuccessor());
        assertEquals(zero, one.getPredecessor());
    }

    @Test
    @DisplayName("有限序数：n 列 (0) 是 n，与 OcGggDefaultOrdinal 的比较一致")
    void finiteOrdinals() {
        OcGggBmsOrdinal three = bms("(0)(0)(0)");
        assertTrue(three.isFinite());
        assertFalse(three.isRegular());
        assertTrue(three.isCountable());
        assertFalse(three.isAleph());
        assertEquals(0, three.compareTo(OcGggDefaultOrdinal.of(3)));
        assertTrue(three.compareTo(OcGggDefaultOrdinal.of(2)) > 0);
        assertTrue(three.compareTo(OcGggDefaultOrdinal.of(4)) < 0);
        // 反方向：DefaultOrdinal 修正后的 compareTo 同样正确（旧代码在此强转崩溃）。
        assertEquals(0, OcGggDefaultOrdinal.of(3).compareTo(three));
        assertTrue(OcGggDefaultOrdinal.of(2).compareTo(three) < 0);
        assertTrue(OcGggDefaultOrdinal.of(5).compareTo(three) > 0);
        // 0 与 1：0 列是 0；1 列 (0) 是 1 且按约定是正则的。
        OcGggBmsOrdinal zero = OcGggBmsOrdinal.of(new int[0][]);
        OcGggBmsOrdinal one = bms("(0)");
        assertTrue(zero.isFinite() && one.isFinite());
        assertFalse(zero.isRegular());
        assertTrue(one.isRegular());
    }

    @Test
    @DisplayName("ω 的序数契约：基本列、正则约定与调用方错误")
    void omegaContract() {
        OcGggBmsOrdinal omega = bms("(0)(1)");
        assertEquals("()", omega.getFsElement(0).orElseThrow().toString());
        assertEquals("(0)", omega.getFsElement(1).orElseThrow().toString());
        assertEquals(0, omega.getFsElement(2).orElseThrow().compareTo(bms("(0)(0)")));
        // ω 高于一切有限序数。
        assertTrue(omega.compareTo(OcGggDefaultOrdinal.of(5)) > 0);
        assertTrue(OcGggDefaultOrdinal.of(5).compareTo(omega) < 0);
        // 正则性的保守约定：ω 本身算正则。
        assertTrue(omega.isRegular());
        // 基本列下标为负是调用方错误。
        assertThrows(IllegalArgumentException.class, () -> omega.getFsElement(-1));
        // LNZ 无父：非标准式，调用方错误。
        OcGggBmsOrdinal noBadRoot = bms("(0)(1)(0,1)");
        assertThrows(IllegalArgumentException.class, () -> noBadRoot.getFsElement(0));
    }

    @Test
    @DisplayName("诚实预算：展开宽度超过 MAX_EXPANSION_COLUMNS 报告 empty")
    void expansionBudget() {
        OcGggBmsOrdinal omega = bms("(0)(1)");
        // ω 的坏部长度是 1，S[2048] 有 2048 列，恰好可物化；S[2049] 超出预算。
        assertTrue(omega.getFsElement(OcGggBmsOrdinal.MAX_EXPANSION_COLUMNS).isPresent());
        assertTrue(omega.getFsElement(OcGggBmsOrdinal.MAX_EXPANSION_COLUMNS + 1).isEmpty());
    }

    @Test
    @DisplayName("排序：ε₀ > ω^ω，前缀与长度规则")
    void ordering() {
        // (0,0)(1,1) = ε₀ > (0)(1)(2) = ω^ω：第二列 (1,1) > (1)。
        assertTrue(bms("(0,0)(1,1)").compareTo(bms("(0)(1)(2)")) > 0);
        assertTrue(bms("(0)(1,1)").compareTo(bms("(0)(1)(2)")) > 0);
        // 公共列全等则列多者大。
        assertTrue(bms("(0)(1)(1)").compareTo(bms("(0)(1)")) > 0);
        assertTrue(bms("(0)(1)").compareTo(bms("(0)(0)")) > 0);
        // 反对称与传递性抽查。
        OcGggBmsOrdinal omega = bms("(0)(1)");
        OcGggBmsOrdinal omegaOmega = bms("(0)(1)(2)");
        OcGggBmsOrdinal epsilonZero = bms("(0,0)(1,1)");
        assertTrue(omega.compareTo(omegaOmega) < 0 && omegaOmega.compareTo(omega) > 0);
        assertTrue(omega.compareTo(omegaOmega) < 0 && omegaOmega.compareTo(epsilonZero) < 0
                && omega.compareTo(epsilonZero) < 0);
        // 补零写法与规范写法相等、哈希相同、compareTo 为 0。
        OcGggBmsOrdinal padded = OcGggBmsOrdinal.of(new int[][]{{0, 0}, {1, 1, 0}});
        OcGggBmsOrdinal original = bms("(0)(1,1)");
        assertEquals(original, padded);
        assertEquals(original.hashCode(), padded.hashCode());
        assertEquals(0, padded.compareTo(original));
        // 访问器委托给矩阵。
        assertEquals(2, padded.rows());
        assertEquals(2, padded.length());
        // toString 与矩阵写法一致。
        assertEquals("(0)(1)(2)", omegaOmega.toString());
    }

    @Test
    @DisplayName("跨记号：BMS 与 NRBMS 互比抛 UnsupportedOperationException")
    void crossNotation() {
        OcGggBmsOrdinal omega = bms("(0)(1)");
        OcGggNonRecursiveBms one = OcGggNonRecursiveBms.parse("(1)");
        assertThrows(UnsupportedOperationException.class, () -> omega.compareTo(one));
        assertThrows(UnsupportedOperationException.class, () -> one.compareTo(omega));
    }
}
