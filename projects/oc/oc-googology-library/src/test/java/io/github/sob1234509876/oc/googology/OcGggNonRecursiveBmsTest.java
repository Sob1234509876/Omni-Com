package io.github.sob1234509876.oc.googology;

import io.github.sob1234509876.oc.googology.internal.OcGggDefaultOrdinal;
import io.github.sob1234509876.oc.googology.internal.bms.OcGggBmsOrdinal;
import io.github.sob1234509876.oc.googology.internal.bms.OcGggNonRecursiveBms;
import io.github.sob1234509876.oc.googology.internal.bms.OcGggNonRecursiveExpansion;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OcGggNonRecursiveBmsTest {

    private static OcGggNonRecursiveBms nrbms(String text) {
        return OcGggNonRecursiveBms.parse(text);
    }

    @Test
    @DisplayName("NRBMS 金例：列末的 0 可以任意添加")
    void paddedWriting() {
        OcGggNonRecursiveBms padded = nrbms("(1,1,1,1,0)(2,2,1,0,0)(3,3,2,0,0)");
        OcGggNonRecursiveBms canonical = nrbms("(1,1,1,1)(2,2,1)(3,3,2)");
        assertEquals(canonical, padded);
        assertEquals(canonical.hashCode(), padded.hashCode());
        assertEquals("(1,1,1,1)(2,2,1)(3,3,2)", padded.toString());
        assertEquals(0, padded.compareTo(canonical));
    }

    @Test
    @DisplayName("首列必须是若干的 1，末列必须有非零项")
    void requireNonRecursiveForm() {
        assertThrows(IllegalArgumentException.class, () -> nrbms("(0)(1,1)"));
        // of(int[][]) 同样校验首列（不是 parse 专属）。
        assertThrows(IllegalArgumentException.class, () -> OcGggNonRecursiveBms.of(new int[][]{{0}, {1, 1}}));
        assertEquals("(1,1)(2,2)", OcGggNonRecursiveBms.of(new int[][]{{1, 1}, {2, 2}}).toString());
        // 单独的 (0) 末列不是标准式。
        assertThrows(IllegalArgumentException.class, () -> nrbms("(1,1,1)(0)"));
    }

    @Test
    @DisplayName("NRBMS 算例一：末列 (1) 是后继")
    void successorExample() {
        OcGggNonRecursiveBms successor = nrbms("(1,1,1)(2,2)(1)");
        OcGggNonRecursiveBms predecessor = nrbms("(1,1,1)(2,2)");
        assertTrue(successor.isSuccessor());
        assertFalse(successor.isZero());
        assertEquals("(1,1,1)(2,2)(1)", successor.toString());
        // (1,1,1)(2,2)(1) = (1,1,1)(2,2) + 1。
        assertEquals(predecessor, successor.getPredecessor());
        assertEquals(Optional.of(predecessor), successor.predecessor());
        // 前驱再加一回到原式。
        assertEquals(successor, predecessor.successor());
        // 后继没有基本列，也没有非递归展开。
        assertEquals(Optional.empty(), successor.getFsElement(0));
        assertEquals(Optional.empty(), successor.nonRecursiveExpansion());
    }

    @Test
    @DisplayName("NRBMS 算例二：坏根存在时按 BMS 规则展开")
    void badRootExpansion() {
        OcGggNonRecursiveBms limit = nrbms("(1,1,1)(2,2)(3,3,1,1)");
        assertTrue(limit.hasBadRoot());
        assertEquals(Optional.of(nrbms("(1,1,1)")), limit.fundamentalSequence(0));
        assertEquals(Optional.of(nrbms("(1,1,1)(2,2)")), limit.fundamentalSequence(1));
        assertEquals(Optional.of(nrbms("(1,1,1)(2,2)(3,3,1)")), limit.fundamentalSequence(2));
        assertEquals(Optional.of(nrbms("(1,1,1)(2,2)(3,3,1)(4,4,2)")), limit.fundamentalSequence(3));
        // 坏根情形没有非递归展开。
        assertEquals(Optional.empty(), limit.nonRecursiveExpansion());
        // 接口的基本列与领域方法一致。
        assertEquals(0, limit.getFsElement(2).orElseThrow()
                .compareTo(nrbms("(1,1,1)(2,2)(3,3,1)")));
    }

    @Test
    @DisplayName("NRBMS 算例三：非递归展开是无穷列描述")
    void nonRecursiveExpansionExample() {
        OcGggNonRecursiveBms nonRecursive = nrbms("(1,1,1)(2,2,1)");
        assertFalse(nonRecursive.hasBadRoot());
        assertFalse(nonRecursive.isZero());
        assertFalse(nonRecursive.isSuccessor());
        // 非递归展开是无穷列描述，不是有限矩阵：没有有限基本列元素。
        assertEquals(Optional.empty(), nonRecursive.fundamentalSequence(0));
        assertEquals(Optional.empty(), nonRecursive.getFsElement(0));
        OcGggNonRecursiveExpansion expansion = nonRecursive.nonRecursiveExpansion().orElseThrow();
        assertEquals("(1,1,1)(2,2)", expansion.fixed().toString());
        assertEquals(java.util.List.of(3, 3), expansion.column());
        assertEquals("(1,1,1)(2,2)(3,3,1,1,1,1,…)", expansion.toString());
    }

    @Test
    @DisplayName("NRBMS 非递归展开例二：(1,1)(2,2,1)(3,1)")
    void nonRecursiveExpansionSecondExample() {
        OcGggNonRecursiveExpansion second = nrbms("(1,1)(2,2,1)(3,1)").nonRecursiveExpansion().orElseThrow();
        assertEquals("(1,1)(2,2,1)(3)", second.fixed().toString());
        assertEquals(java.util.List.of(4), second.column());
        assertEquals("(1,1)(2,2,1)(3)(4,1,1,1,1,…)", second.toString());
    }

    @Test
    @DisplayName("零与序数契约：空矩阵是 0，非空全是超限")
    void zeroAndContract() {
        OcGggNonRecursiveBms zero = nrbms("()");
        assertTrue(zero.isZero() && zero.isEmpty());
        assertTrue(zero.isFinite());
        assertTrue(zero.isCountable());
        assertFalse(zero.isAleph());
        assertFalse(zero.isRegular());
        assertFalse(zero.isSuccessor());
        assertEquals(0, zero.compareTo(OcGggDefaultOrdinal.of(0)));
        assertTrue(zero.compareTo(OcGggDefaultOrdinal.of(2)) < 0);
        // 非空的非递归序数高于一切有限序数。
        OcGggNonRecursiveBms one = nrbms("(1)");
        assertFalse(one.isFinite());
        assertTrue(one.isSuccessor());
        assertTrue(one.compareTo(OcGggDefaultOrdinal.of(5)) > 0);
        assertTrue(OcGggDefaultOrdinal.of(5).compareTo(one) < 0);
        // 负下标被拒绝。
        assertThrows(IllegalArgumentException.class, () -> nrbms("(1)").getFsElement(-1));
        assertThrows(IllegalArgumentException.class, () -> nrbms("(1,1)(2,2,1)").fundamentalSequence(-1));
    }

    @Test
    @DisplayName("NRBMS 比较：字典序，前缀更小")
    void ordering() {
        OcGggNonRecursiveBms predecessor = nrbms("(1,1,1)(2,2)");
        OcGggNonRecursiveBms successor = nrbms("(1,1,1)(2,2)(1)");
        assertTrue(predecessor.compareTo(successor) < 0);
        assertTrue(successor.compareTo(predecessor) > 0);
        // 补零写法与规范写法比较为 0；跨记号互比抛 UnsupportedOperationException。
        OcGggNonRecursiveBms padded = nrbms("(1,1,1,1,0)(2,2,1,0,0)(3,3,2,0,0)");
        OcGggNonRecursiveBms canonical = nrbms("(1,1,1,1)(2,2,1)(3,3,2)");
        assertEquals(0, padded.compareTo(canonical));
        assertThrows(UnsupportedOperationException.class, () -> canonical.compareTo(OcGggBmsOrdinal.of(new int[][]{{0}})));
        assertThrows(UnsupportedOperationException.class,
                () -> OcGggBmsOrdinal.of(new int[][]{{0}}).compareTo(canonical));
    }
}
