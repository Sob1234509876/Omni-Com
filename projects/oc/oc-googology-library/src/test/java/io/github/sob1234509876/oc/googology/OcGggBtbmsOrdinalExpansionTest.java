package io.github.sob1234509876.oc.googology;

import io.github.sob1234509876.oc.googology.internal.btbms.OcGggBtbmsMatrix;
import io.github.sob1234509876.oc.googology.internal.btbms.OcGggBtbmsOrdinal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OcGggBtbmsOrdinalExpansionTest {

    private static OcGggBtbmsOrdinal btbms(String text) {
        return OcGggBtbmsOrdinal.of(OcGggBtbmsMatrix.parse(text));
    }

    private static String fs(OcGggBtbmsOrdinal base, int index) {
        return base.getFsElement(index).orElseThrow().toString();
    }

    /*
     * 定义原文的两个验收例子（文内写法 (0)(1(2,1)) 与 (0)(1(2,1),1)，本记号的文本形式要写 ^）。
     * 两者的一般展开坏根都是根列 "(0)"（内部 0 基列标 0 的首列）；阶差分别是 2 与 1，对应任务给定的
     * 提升偏移 (2,0,0,...) 与 (1,1,1,...)：第一例的副本链每层加深、链上值每步加 2（深层无副本内容，
     * 其余偏移为 0）；第二例的副本是并列列、每行每步加 1（多余的 1 没有行可落，忽略）。
     */
    @Test
    @DisplayName("验收例子一：(0)(1^(2,1)) 的坏根为 (0)，阶差 2（提升偏移 (2,0,0,...)）")
    void acceptanceExampleOne() {
        OcGggBtbmsOrdinal example = btbms("(0)(1^(2,1))");
        // 副本逐层嵌在停止列的位置：E[n] 的链每层加深，链上值 3,5,7 每步 +2 = 阶差。
        assertEquals("(0)(1^(2)(3))", fs(example, 1));
        assertEquals("(0)(1^(2)(3^(4)(5)))", fs(example, 2));
        assertEquals("(0)(1^(2)(3^(4)(5^(6)(7))))", fs(example, 3));
        // E[0] 是去掉停止列。
        assertEquals("(0)(1)", fs(example, 0));
        // 基本列严格递增且都在本式之下。
        assertTrue(example.getFsElement(1).orElseThrow().compareTo(example.getFsElement(2).orElseThrow()) < 0);
        assertTrue(example.getFsElement(3).orElseThrow().compareTo(example) < 0);
    }

    @Test
    @DisplayName("验收例子二：(0)(1^(2,1),1) 的坏根为 (0)，阶差 1（提升偏移 (1,1,1,...)）")
    void acceptanceExampleTwo() {
        OcGggBtbmsOrdinal example = btbms("(0)(1^(2,1),1)");
        // 停止列在顶层：副本并列接回，行值 1,2,3 每步 +1 = 阶差，行 (2,1)->(3,2)->(4,3) 同步 +1。
        assertEquals("(0)(1^(2,1))", fs(example, 1));
        assertEquals("(0)(1^(2,1))(2^(3,2))", fs(example, 2));
        assertEquals("(0)(1^(2,1))(2^(3,2))(3^(4,3))", fs(example, 3));
        // E[0] 是去掉停止列（这里就是末列本体）后的式子。
        assertEquals("(0)", fs(example, 0));
    }

    @Test
    @DisplayName("推导：(0)(1)=ω 的 E[n] 是 n+1 个空列（n 份复制，参考实现的索引约定）")
    void omegaSequence() {
        OcGggBtbmsOrdinal omega = btbms("(0)(1)");
        assertEquals("(0)", fs(omega, 0));
        assertEquals("(0)(0)", fs(omega, 1));
        assertEquals("(0)(0)(0)", fs(omega, 2));
        assertEquals("(0)(0)(0)(0)", fs(omega, 3));
        // ω[1] 恰是 (A 去末列) 再后继：追加一个空列。
        assertEquals(0, omega.getFsElement(1).orElseThrow()
                .compareTo(btbms(omega.matrix().removeLastColumn() + "(0)")));
        // 与有限序数的交叉比较：ω[n] 的副本是 n 份，值是 n+1。
        assertEquals(0, omega.getFsElement(2).orElseThrow().compareTo(btbms("(0)(0)(0)")));
        assertTrue(omega.getFsElement(3).orElseThrow().compareTo(btbms("(0)(0)(0)(0)")) == 0);
    }

    @Test
    @DisplayName("特殊规则：末列单项且根列为直接外部列；单独成列时参考实现多补一份复制")
    void specialRule() {
        // 停止列 (2) 单项、值 2 恰为其外部列 (0)(1^(2)(2)) 第二列的 0 基列标 1。
        OcGggBtbmsOrdinal example = btbms("(0)(1^(2)(2))");
        // 前缀为空：参考实现在 replicate index 之前先放一份 base，所以 E[1] 已有两份复制。
        assertEquals("(0)(1^(2),1^(2))", fs(example, 1));
        assertEquals("(0)(1^(2),1^(2),1^(2))", fs(example, 2));
        // 嵌套一层（tLayer = 2）走递归分支，同样的加一复制。
        OcGggBtbmsOrdinal nested = btbms("(0)(1^(2^(3)))");
        assertEquals("(0)(1^(2,2))", fs(nested, 1));
        assertEquals("(0)(1^(2,2,2))", fs(nested, 2));
    }

    @Test
    @DisplayName("特殊规则（单列高度矩阵）：(0)(1^(2)) 的 E[n] 是同列 n+1 份去尾列副本")
    void specialRuleSingleHeightColumn() {
        // 停止列是内部层级 (2)：单项、值 2 恰为其外部列 (0)(1^(2)) 第二列的 0 基列标 1 加一。
        // expandSpecial 的基份是去掉高度矩阵末列的副本，这里末列即整列，所以基份退化成裸项 1；
        // 前缀为空再补一份，共 n+1 份并列在同列（Btbm.hs isSpecial/expandSpecial 直接推论）。
        OcGggBtbmsOrdinal example = btbms("(0)(1^(2))");
        assertEquals("(0)(1)", fs(example, 0));
        assertEquals("(0)(1,1)", fs(example, 1));
        assertEquals("(0)(1,1,1)", fs(example, 2));
        assertEquals("(0)(1,1,1,1)", fs(example, 3));
        // 序数方向抽查：带高度矩阵的列压过并列普通列（plainCmp：项先比值后比高度）。
        assertTrue(example.compareTo(btbms("(0)(1)(1)")) > 0);
        // 覆盖界（BtbmsOmn.hs boundBtbms）：(0)(1^(2)(2)) 在双列高度矩阵下仍走同一分支。
        OcGggBtbmsOrdinal bound = btbms("(0)(1^(2)(2))");
        assertEquals("(0)(1^(2),1^(2),1^(2),1^(2))", fs(bound, 3));
    }

    @Test
    @DisplayName("一般规则分支二：根列是所在层级末列，减一余项非空时展开接回根列余项")
    void generalBranchTwo() {
        OcGggBtbmsOrdinal example = btbms("(0)(1^(2,2^(3,3)))");
        assertEquals("(0)(1^(2,2^(3,2)))", fs(example, 1));
        assertEquals("(0)(1^(2,2^(3,2^(4,2))))", fs(example, 2));
    }

    @Test
    @DisplayName("坏矩阵：所有者根分支要求减一余项非空，为空时抛 IllegalArgumentException")
    void badMatrix() throws Exception {
        // 论文 §1.2 的所有者根分支显式要求 U 非空（"require U ≠ ∅"）；参考实现此处以 'Illegal
        // state' 崩溃（Lean 移植记录为 none）。该情形在标准表达式上不可达（论文证明了根扫描不会
        // 耗尽），仅在满足本库两条合法性约束但违反更深标准式条件的原始式上可能出现，因此这里用
        // 反射直接构造该分支状态来钉住守卫行为：branch 2 + n ≥ 1 + 余项为空 → 抛出。
        OcGggBtbmsOrdinal base = btbms("(0)(1^(2,2^(3,3)))");
        Class<?> analysisClass = Class.forName(
                "io.github.sob1234509876.oc.googology.internal.btbms.OcGggBtbmsAnalysis");
        Method of = analysisClass.getDeclaredMethod("of", OcGggBtbmsMatrix.class);
        of.setAccessible(true);
        Object analysis = of.invoke(null, base.matrix());
        setInt(analysisClass, analysis, "appending", 2);
        Method standardCase = analysisClass.getDeclaredMethod("standardCase", int.class);
        standardCase.setAccessible(true);
        for (int n = 1; n <= 3; n++) {
            final int index = n;
            // Method.invoke 把目标异常包进 InvocationTargetException，这里解包后按语义直接断言。
            IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class, () -> {
                try {
                    standardCase.invoke(analysis, index);
                } catch (InvocationTargetException e) {
                    throw asRuntimeException(e.getCause());
                }
            });
            assertTrue(thrown.getMessage().contains("bad matrix"));
        }
        // n = 0 只删除停止列（内部层级 (3,3) 的尾列），不进入坏分支：该列删除后内部矩阵变空，
        // 第二个内部项失去高度矩阵，得到 (0)(1^(2,2))（与参考实现在 index 0 时不崩溃一致）。
        Object zero = standardCase.invoke(analysis, 0);
        assertEquals("(0)(1^(2,2))", zero.toString());
    }

    // 反射辅助：把反射调用的目标异常恢复为其运行时形态。
    private static RuntimeException asRuntimeException(Throwable cause) {
        if (cause instanceof RuntimeException runtime) {
            return runtime;
        }
        throw new IllegalStateException(cause);
    }

    private static void setInt(Class<?> type, Object instance, String field, int value) throws Exception {
        Field f = type.getDeclaredField(field);
        f.setAccessible(true);
        f.setInt(instance, value);
    }

    @Test
    @DisplayName("诚实预算：展开规模超过 MAX_EXPANSION_COLUMNS 抛 IllegalArgumentException")
    void expansionBudget() {
        OcGggBtbmsOrdinal example = btbms("(0)(1^(2,1))");
        // 副本规模约为 2n 列：n = 1023 恰好在 2048 预算内，n = 1024 超限。
        assertTrue(example.getFsElement(OcGggBtbmsOrdinal.MAX_EXPANSION_COLUMNS / 2 - 1).isPresent());
        assertThrows(IllegalArgumentException.class,
                () -> example.getFsElement(OcGggBtbmsOrdinal.MAX_EXPANSION_COLUMNS / 2));
    }

    @Test
    @DisplayName("FS 一致性：E[1] 不低于 (A 去末列)+1，序列严格递增且都小于 A，展开结果可再展开")
    void expansionConsistency() {
        List<OcGggBtbmsOrdinal> limits = List.of(
                btbms("(0)(1)"),
                btbms("(0)(1^(2))"),
                btbms("(0)(1^(2,1))"),
                btbms("(0)(1^(2,1),1)"),
                btbms("(0)(1^(2)(2))"),
                btbms("(0)(1^(2^(3)))"),
                btbms("(0)(1^(2,2^(3,3)))"),
                btbms("(0)(1^(2)(3))"));
        boolean allPresent = true;
        boolean allAbovePrefixSuccessor = true;
        boolean allBelow = true;
        boolean allIncreasing = true;
        boolean allClosed = true;
        int expanded = 0;
        for (OcGggBtbmsOrdinal base : limits) {
            List<OcGggBtbmsOrdinal> sequence = new java.util.ArrayList<>();
            for (int index = 1; index <= 4; index++) {
                Optional<OcGggBtbmsOrdinal> element = base.getFsElement(index).map(OcGggBtbmsOrdinal.class::cast);
                if (element.isEmpty()) {
                    allPresent = false;
                    break;
                }
                sequence.add(element.get());
                expanded++;
            }
            for (OcGggBtbmsOrdinal element : sequence) {
                // 方向性断言：E[1] 至少是 (A 去末列) + 1。
                OcGggBtbmsOrdinal prefixSuccessor = OcGggBtbmsOrdinal.of(OcGggBtbmsMatrix.parse(
                        base.matrix().removeLastColumn() + "(0)"));
                allAbovePrefixSuccessor &= element.compareTo(prefixSuccessor) >= 0;
                allBelow &= element.compareTo(base) < 0;
                // 闭包：极限元素仍是本记号能继续展开的式子。
                if (!element.isZero() && !element.isSuccessor()) {
                    allClosed &= element.getFsElement(1).isPresent();
                }
            }
            for (int index = 1; index < sequence.size(); index++) {
                allIncreasing &= sequence.get(index - 1).compareTo(sequence.get(index)) < 0;
            }
        }
        assertTrue(allPresent && expanded == limits.size() * 4);
        assertTrue(allAbovePrefixSuccessor);
        assertTrue(allBelow);
        assertTrue(allIncreasing);
        assertTrue(allClosed);
    }
}
