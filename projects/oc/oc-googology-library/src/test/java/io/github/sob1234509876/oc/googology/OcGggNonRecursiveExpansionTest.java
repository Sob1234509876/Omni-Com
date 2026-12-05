package io.github.sob1234509876.oc.googology;

import io.github.sob1234509876.oc.googology.internal.bms.OcGggBmsMatrix;
import io.github.sob1234509876.oc.googology.internal.bms.OcGggNonRecursiveExpansion;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OcGggNonRecursiveExpansionTest {

    @Test
    @DisplayName("记录的两个分量：fixed 截断列、column 是无穷尾前的有限行")
    void components() {
        OcGggNonRecursiveExpansion expansion = new OcGggNonRecursiveExpansion(
                OcGggBmsMatrix.parse("(1,1,1)(2,2)"), List.of(3, 3));
        assertEquals(OcGggBmsMatrix.parse("(1,1,1)(2,2)"), expansion.fixed());
        assertEquals(List.of(3, 3), expansion.column());
        // 文章的记法：单字符省略号 … 表示后面全为 1 的无穷尾。
        assertEquals("(1,1,1)(2,2)(3,3,1,1,1,1,…)", expansion.toString());
    }

    @Test
    @DisplayName("column 被 freeze：传入的列表改不动记录")
    void frozenColumn() {
        List<Integer> mutable = new ArrayList<>(List.of(4));
        OcGggNonRecursiveExpansion expansion = new OcGggNonRecursiveExpansion(
                OcGggBmsMatrix.parse("(1,1)(2,2,1)(3)"), mutable);
        mutable.add(99);
        assertEquals(List.of(4), expansion.column());
        assertThrows(UnsupportedOperationException.class, () -> expansion.column().add(1));
    }

    @Test
    @DisplayName("空 column 渲染成 (1,1,1,1,…) 直接接在 fixed 后面")
    void emptyColumnRendering() {
        // LNZ 在首行时截断列为空：记录的 fixed 里没有截断列。
        OcGggNonRecursiveExpansion expansion = new OcGggNonRecursiveExpansion(
                OcGggBmsMatrix.parse("()"), List.of());
        assertEquals("()(1,1,1,1,…)", expansion.toString());
    }

    @Test
    @DisplayName("相等与判空校验")
    void equalityAndNullChecks() {
        OcGggNonRecursiveExpansion left = new OcGggNonRecursiveExpansion(
                OcGggBmsMatrix.parse("(1,1,1)(2,2)"), List.of(3, 3));
        OcGggNonRecursiveExpansion right = new OcGggNonRecursiveExpansion(
                OcGggBmsMatrix.parse("(1,1,1)(2,2)"), List.of(3, 3));
        assertEquals(left, right);
        assertEquals(left.hashCode(), right.hashCode());
        assertNotEquals(left, new OcGggNonRecursiveExpansion(OcGggBmsMatrix.parse("(1,1,1)(2,2)"), List.of(3)));
        assertThrows(NullPointerException.class, () -> new OcGggNonRecursiveExpansion(null, List.of(3)));
        assertThrows(NullPointerException.class, () -> new OcGggNonRecursiveExpansion(OcGggBmsMatrix.parse("(1)"), null));
    }
}
