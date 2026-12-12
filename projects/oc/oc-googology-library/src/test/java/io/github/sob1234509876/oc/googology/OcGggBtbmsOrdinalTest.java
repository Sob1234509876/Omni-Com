package io.github.sob1234509876.oc.googology;

import io.github.sob1234509876.oc.googology.internal.OcGggDefaultOrdinal;
import io.github.sob1234509876.oc.googology.internal.bms.OcGggBmsMatrix;
import io.github.sob1234509876.oc.googology.internal.bms.OcGggBmsOrdinal;
import io.github.sob1234509876.oc.googology.internal.btbms.OcGggBtbmsMatrix;
import io.github.sob1234509876.oc.googology.internal.btbms.OcGggBtbmsOrdinal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OcGggBtbmsOrdinalTest {

    private static OcGggBtbmsOrdinal btbms(String text) {
        return OcGggBtbmsOrdinal.of(OcGggBtbmsMatrix.parse(text));
    }

    private static OcGggBmsOrdinal bms(String text) {
        return OcGggBmsOrdinal.of(OcGggBmsMatrix.parse(text));
    }

    @Test
    @DisplayName("解析与渲染：一基文本值、(0) 是空列、^ 高度矩阵、往返一致")
    void parseAndRender() {
        // 空矩阵渲染为空串；一个空列渲染为 "(0)"，"()" 与 "(0)" 相同，但空矩阵与它不等（0 ≠ 1）。
        assertEquals("", OcGggBtbmsMatrix.parse("").toString());
        assertEquals("(0)", OcGggBtbmsMatrix.parse("()").toString());
        assertEquals("(0)", OcGggBtbmsMatrix.parse("(0)").toString());
        assertEquals(btbms("()"), btbms("(0)"));
        assertFalse(btbms("").equals(btbms("(0)")));
        // 嵌套高度矩阵：文内值是内部值加一，^ 后跟一或多个列组。
        assertEquals("(0)(1^(2,1))", OcGggBtbmsMatrix.parse("(0)(1^(2,1))").toString());
        assertEquals("(0)(1^(2)(3))", OcGggBtbmsMatrix.parse("(0)(1^(2)(3))").toString());
        assertEquals("(0)(1^(2)(3^(4)(5)))", OcGggBtbmsMatrix.parse("(0)(1^(2)(3^(4)(5)))").toString());
        // 空格、列索引注解与尾逗号按参考实现宽容接受。
        assertEquals("(0)(1^(2))", OcGggBtbmsMatrix.parse("( 0 )( 1 ^ ( 2 ) )").toString());
        assertEquals(btbms("()"), btbms("(:5)"));
        assertEquals(btbms("(0)(1^(2))"), btbms("(0)(1^(2),)"));
        // 列内尾零按参考实现剥离："(1^(2,0))" 与 "(1^(2))" 相同。
        assertEquals(btbms("(0)(1^(2))"), btbms("(0)(1^(2,0))"));
        // 渲染再解析回到同一个矩阵（值语义相等）。
        for (String text : new String[] {"", "(0)", "(0)(0)", "(0)(1)", "(0)(1^(2,1))", "(0)(1^(2)(3^(4)(5)))",
                "(0)(1^(2,1),1)", "(0)(1^(2,2^(3,3^(4,4),3),2))"}) {
            assertEquals(OcGggBtbmsMatrix.parse(text), OcGggBtbmsMatrix.parse(OcGggBtbmsMatrix.parse(text).toString()),
                    text);
        }
    }

    @Test
    @DisplayName("合法性拒绝：值不小于列标、高度矩阵空列、首项不够外层列标")
    void legalityRejections() {
        // 首列（0 基列标 0）不能有元素：任何非空首列都非法。
        assertThrows(IllegalArgumentException.class, () -> OcGggBtbmsMatrix.parse("1"));
        assertThrows(IllegalArgumentException.class, () -> OcGggBtbmsMatrix.parse("(2)"));
        // 第二列（0 基列标 1）的元素至多内部 0；文内 2 即内部 1，不小于列标。
        assertThrows(IllegalArgumentException.class, () -> OcGggBtbmsMatrix.parse("(0)(2)"));
        // 高度矩阵的列必须非空。
        assertThrows(IllegalArgumentException.class, () -> OcGggBtbmsMatrix.parse("(0)(1^())"));
        // 高度矩阵列的首项必须达到外层列标：第二列（标 1）下的高度列首项至少内部 1。
        assertThrows(IllegalArgumentException.class, () -> OcGggBtbmsMatrix.parse("(0)(1^(1))"));
        // 列中的零项只允许作为尾项（空列的渲染）；列中的零项非法。
        assertThrows(IllegalArgumentException.class, () -> OcGggBtbmsMatrix.parse("(0,1)"));
        assertThrows(IllegalArgumentException.class, () -> OcGggBtbmsMatrix.parse("(0)(1^(0,2))"));
        // 括号不配对与多余输入按参考实现拒绝。
        assertThrows(IllegalArgumentException.class, () -> OcGggBtbmsMatrix.parse("(0(1))"));
        assertThrows(IllegalArgumentException.class, () -> OcGggBtbmsMatrix.parse("(0)(1^(2))x"));
    }

    @Test
    @DisplayName("零与后继：空列个数是有限序数，前驱去掉末列")
    void zeroSuccessorAndPredecessor() {
        OcGggBtbmsOrdinal zero = btbms("");
        OcGggBtbmsOrdinal one = btbms("(0)");
        OcGggBtbmsOrdinal two = btbms("(0)(0)");
        assertTrue(zero.isZero() && zero.isEmpty());
        assertTrue(one.isSuccessor());
        assertEquals(zero, one.getPredecessor());
        assertTrue(two.isSuccessor());
        assertEquals(one, two.getPredecessor());
        // 极限没有前驱。
        OcGggBtbmsOrdinal omega = btbms("(0)(1)");
        assertFalse(omega.isSuccessor());
        assertNull(omega.getPredecessor());
        // 零与后继没有基本列（本库契约；参考实现的原生 fs 在那里返回自身/前驱）。
        assertEquals(Optional.empty(), zero.getFsElement(0));
        assertEquals(Optional.empty(), one.getFsElement(0));
        assertEquals(Optional.empty(), one.getFsElement(3));
        assertTrue(omega.getFsElement(1).isPresent());
        // 基本列下标为负是调用方错误。
        assertThrows(IllegalArgumentException.class, () -> omega.getFsElement(-1));
    }

    @Test
    @DisplayName("有限序数：n 个空列是 n，与 OcGggDefaultOrdinal 双向一致")
    void finiteOrdinals() {
        OcGggBtbmsOrdinal three = btbms("(0)(0)(0)");
        assertTrue(three.isFinite());
        assertFalse(three.isRegular());
        assertTrue(three.isCountable());
        assertFalse(three.isAleph());
        assertEquals(0, three.compareTo(OcGggDefaultOrdinal.of(3)));
        assertTrue(three.compareTo(OcGggDefaultOrdinal.of(2)) > 0);
        assertTrue(three.compareTo(OcGggDefaultOrdinal.of(4)) < 0);
        // 反方向：默认序数一侧的接线（BTBMS 已是默认记号）。
        assertEquals(0, OcGggDefaultOrdinal.of(3).compareTo(three));
        assertTrue(OcGggDefaultOrdinal.of(2).compareTo(three) < 0);
        assertTrue(OcGggDefaultOrdinal.of(5).compareTo(three) > 0);
        // 0 与 1：0 不是正则；1（一个空列）按约定是正则的。
        OcGggBtbmsOrdinal zero = btbms("");
        OcGggBtbmsOrdinal one = btbms("(0)");
        assertTrue(zero.isFinite() && one.isFinite());
        assertFalse(zero.isRegular());
        assertTrue(one.isRegular());
        // 超越序数高于一切有限序数；ω 的正则性保守约定。
        OcGggBtbmsOrdinal omega = btbms("(0)(1)");
        assertTrue(omega.compareTo(OcGggDefaultOrdinal.of(5)) > 0);
        assertTrue(OcGggDefaultOrdinal.of(5).compareTo(omega) < 0);
        assertTrue(omega.isRegular());
    }

    @Test
    @DisplayName("排序：字典序，项先比值后比高度，前缀小者为小")
    void ordering() {
        // 更深的高度矩阵更大。
        assertTrue(btbms("(0)(1^(2))").compareTo(btbms("(0)(1)")) > 0);
        // 项先比值后比高度：同值项比高度（更深的更大），不同值项值大者大。
        assertTrue(btbms("(0)(1)(2)").compareTo(btbms("(0)(1)(2^(3))")) < 0);
        assertTrue(btbms("(0)(1)(2)").compareTo(btbms("(0)(1)(1^(3))")) > 0);
        // 公共列全等则列多者大；前缀小者为小。
        assertTrue(btbms("(0)(1)(1)").compareTo(btbms("(0)(1)")) > 0);
        assertTrue(btbms("(0)").compareTo(btbms("(0)(0)")) < 0);
        // 反对称与传递性抽查。同位项带高度矩阵者大（plainCmp/entryPlainCmp：先比值后比高度），
        // 所以带 (2) 高度的列压过并列的普通列：ω < ω·2 < 高度矩阵式。
        OcGggBtbmsOrdinal omega = btbms("(0)(1)");
        OcGggBtbmsOrdinal deeper = btbms("(0)(1^(2))");
        OcGggBtbmsOrdinal wider = btbms("(0)(1)(1)");
        assertTrue(omega.compareTo(deeper) < 0 && deeper.compareTo(omega) > 0);
        assertTrue(omega.compareTo(wider) < 0 && wider.compareTo(deeper) < 0 && omega.compareTo(deeper) < 0);
        // toString 与矩阵写法一致；访问器委托给矩阵。
        assertEquals("(0)(1^(2))", deeper.toString());
        assertEquals(2, btbms("(0)(1)").length());
        assertFalse(btbms("(0)(1)").matrix().endsWithEmptyColumn());
    }

    @Test
    @DisplayName("跨记号：BTBMS 与 BMS 互比抛 UnsupportedOperationException")
    void crossNotation() {
        OcGggBtbmsOrdinal omega = btbms("(0)(1)");
        OcGggBmsOrdinal bmsOmega = bms("(0)(1)");
        assertThrows(UnsupportedOperationException.class, () -> omega.compareTo(bmsOmega));
        assertThrows(UnsupportedOperationException.class, () -> bmsOmega.compareTo(omega));
    }
}
