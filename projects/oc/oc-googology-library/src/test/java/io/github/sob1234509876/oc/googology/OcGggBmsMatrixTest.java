package io.github.sob1234509876.oc.googology;

import io.github.sob1234509876.oc.googology.internal.bms.OcGggBmsMatrix;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OcGggBmsMatrixTest {

    @Test
    @DisplayName("矩阵的书写形式与访问器")
    void matrixShape() {
        OcGggBmsMatrix matrix = OcGggBmsMatrix.of(new int[][]{{0}, {1, 1}, {2}});
        assertEquals("(0)(1,1)(2)", matrix.toString());
        assertEquals(2, matrix.rows());
        assertEquals(3, matrix.length());
        assertEquals(3, matrix.columns().size());
        assertEquals(List.of(0), matrix.columns().get(0));
        assertEquals(List.of(1, 1), matrix.columns().get(1));
        // 矩阵不可变：外层与内层列表都不能改。
        assertThrows(UnsupportedOperationException.class, () -> matrix.columns().add(List.of(0)));
        assertThrows(UnsupportedOperationException.class, () -> matrix.columns().get(0).add(1));
        // 空矩阵合法：长度 0、行数 0、渲染 ()。
        assertTrue(OcGggBmsMatrix.canonical(new int[0][]).isEmpty());
        assertEquals(0, OcGggBmsMatrix.canonical(new int[0][]).rows());
        assertEquals("()", OcGggBmsMatrix.canonical(new int[0][]).toString());
    }

    @Test
    @DisplayName("of 只接受规范写法：列末 0、空列、负数都被拒绝")
    void ofIsStrict() {
        assertThrows(IllegalArgumentException.class, () -> OcGggBmsMatrix.of(new int[][]{{0}, {1, 0}}));
        assertThrows(IllegalArgumentException.class, () -> OcGggBmsMatrix.of(new int[][]{{0}, {}}));
        assertThrows(IllegalArgumentException.class, () -> OcGggBmsMatrix.of(new int[][]{{0}, {-1}}));
        assertThrows(NullPointerException.class, () -> OcGggBmsMatrix.of(new int[][]{{0}, null}));
    }

    @Test
    @DisplayName("canonical 规范形：补零折叠、全零列变 (0)、standard 标志")
    void canonicalization() {
        // BMS(0)(1)(2) = BMS(0,0)(1,0)(2,0) = BMS(0,0,0)(1,0,0)(2,0,0)。
        OcGggBmsMatrix oneRow = OcGggBmsMatrix.of(new int[][]{{0}, {1}, {2}});
        OcGggBmsMatrix twoRows = OcGggBmsMatrix.canonical(new int[][]{{0, 0}, {1, 0}, {2, 0}});
        OcGggBmsMatrix threeRows = OcGggBmsMatrix.canonical(new int[][]{{0, 0, 0}, {1, 0, 0}, {2, 0, 0}});
        assertEquals(oneRow, twoRows);
        assertEquals(oneRow, threeRows);
        assertEquals(oneRow.hashCode(), twoRows.hashCode());
        assertTrue(oneRow.standard());
        assertFalse(twoRows.standard());
        assertFalse(threeRows.standard());
        // 补出来的 0 行被删掉：三行写法渲染成一行。
        assertEquals("(0)(1)(2)", threeRows.toString());
        assertEquals(1, threeRows.rows());
        // 全零列折叠成 (0)，但列本身永不删。
        assertEquals("(0)", OcGggBmsMatrix.canonical(new int[][]{{0, 0, 0}}).toString());
        assertEquals(OcGggBmsMatrix.of(new int[][]{{0}, {1, 1}}),
                OcGggBmsMatrix.canonical(new int[][]{{0, 0}, {1, 1}}));
        assertThrows(IllegalArgumentException.class, () -> OcGggBmsMatrix.canonical(new int[][]{{0}, {}}));
        // builder 与 canonical 等价。
        assertEquals(twoRows, OcGggBmsMatrix.builder().column(0, 0).column(1, 0).column(2, 0).build());
    }

    @Test
    @DisplayName("parse：规范化、拒绝坏输入、渲染往返")
    void parsing() {
        assertEquals(OcGggBmsMatrix.canonical(new int[][]{{0}, {1, 1}, {2, 0}}),
                OcGggBmsMatrix.parse("(0)(1,1)(2,0)"));
        assertFalse(OcGggBmsMatrix.parse("(0)(1,1)(2,0)").standard());
        assertTrue(OcGggBmsMatrix.parse("(0)(1,1)(2)").standard());
        // 未闭合的列被拒绝。
        assertThrows(IllegalArgumentException.class, () -> OcGggBmsMatrix.parse("(0)(1"));
        // 空列被拒绝（() 只表示整个空矩阵）。
        assertThrows(IllegalArgumentException.class, () -> OcGggBmsMatrix.parse("(0)()"));
        // 负数不是自然数。
        assertThrows(IllegalArgumentException.class, () -> OcGggBmsMatrix.parse("(0,-1)"));
        assertThrows(IllegalArgumentException.class, () -> OcGggBmsMatrix.parse("(0)x(1)"));
        assertEquals(OcGggBmsMatrix.canonical(new int[0][]), OcGggBmsMatrix.parse("()"));
        assertEquals(OcGggBmsMatrix.canonical(new int[0][]), OcGggBmsMatrix.parse("  "));
        // 列间与数字周围的空白被忽略。
        assertEquals(OcGggBmsMatrix.parse("(0)(1,1)"), OcGggBmsMatrix.parse(" (0) ( 1 , 1 ) "));
        List<OcGggBmsMatrix> matrices = List.of(
                OcGggBmsMatrix.canonical(new int[0][]),
                OcGggBmsMatrix.of(new int[][]{{0}}),
                OcGggBmsMatrix.of(new int[][]{{0}, {0}}),
                OcGggBmsMatrix.of(new int[][]{{0}, {1}}),
                OcGggBmsMatrix.of(new int[][]{{0}, {1, 1}}),
                OcGggBmsMatrix.of(new int[][]{{0}, {1}, {2}}),
                OcGggBmsMatrix.canonical(new int[][]{{0, 0}, {1, 1}}),
                OcGggBmsMatrix.canonical(new int[][]{{0, 0}, {1, 1}, {2, 0}}));
        for (OcGggBmsMatrix matrix : matrices) {
            OcGggBmsMatrix parsed = OcGggBmsMatrix.parse(matrix.toString());
            assertEquals(matrix, parsed);
            assertEquals(matrix.toString(), parsed.toString());
        }
    }

    @Test
    @DisplayName("列的追加与移除：后继步与前驱步")
    void columnSteps() {
        OcGggBmsMatrix omega = OcGggBmsMatrix.parse("(0)(1)");
        assertEquals("(0)(1)(0)", omega.appendColumn(0).toString());
        assertEquals(omega, omega.appendColumn(0).removeLastColumn());
        assertEquals(OcGggBmsMatrix.parse("()"), OcGggBmsMatrix.parse("()").removeLastColumn());
        assertThrows(IllegalArgumentException.class, () -> omega.appendColumn());
        assertThrows(IllegalArgumentException.class, () -> omega.appendColumn(1, -1));
    }
}
