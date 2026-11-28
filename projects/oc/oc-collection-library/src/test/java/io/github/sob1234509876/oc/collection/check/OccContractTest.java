package io.github.sob1234509876.oc.collection.check;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.collection.OccObservableMap;
import io.github.sob1234509876.oc.collection.OccObservableSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The delegation contract and determinism sections of the former collection self check: the
 * equals/hashCode/toString contracts of List/Set/Map hold unchanged, the default factories keep
 * insertion order and over(...) keeps wrapping an external collection alive.
 */
@DisplayName("契约与确定性")
class OccContractTest {

    @Test
    @DisplayName("equals/hashCode/toString 委托底层集合")
    void delegation() {
        OccObservableList<String> list = Occ.list();
        list.addAll(List.of("a", "b"));
        List<String> plain = List.of("a", "b");
        // List equals 委托
        assertTrue(list.equals(plain));
        // List hashCode 委托
        assertEquals(plain.hashCode(), list.hashCode());
        // List toString 委托
        assertEquals("[a, b]", list.toString());

        OccObservableSet<String> set = Occ.set();
        set.addAll(List.of("a", "b"));
        Set<String> plainSet = new LinkedHashSet<>(List.of("a", "b"));
        // Set equals 委托
        assertTrue(set.equals(plainSet));
        // Set hashCode 委托
        assertEquals(plainSet.hashCode(), set.hashCode());

        OccObservableMap<String, Integer> map = Occ.map();
        map.put("a", 1);
        Map<String, Integer> plainMap = Map.of("a", 1);
        // Map equals 委托
        assertTrue(map.equals(plainMap));
        // Map hashCode 委托
        assertEquals(plainMap.hashCode(), map.hashCode());
    }

    @Test
    @DisplayName("默认工厂保插入序、over 包装外部集合继续生效")
    void determinism() {
        OccObservableSet<Integer> set = Occ.set();
        set.addAll(List.of(5, 3, 9, 1));
        // LinkedHashSet 保插入序
        assertEquals("[5, 3, 9, 1]", set.toString());

        OccObservableMap<String, Integer> map = Occ.map();
        map.put("b", 2);
        map.put("a", 1);
        // LinkedHashMap 保插入序
        assertEquals("{b=2, a=1}", map.toString());

        OccObservableList<String> list = Occ.overList(new ArrayList<>(List.of("x")));
        list.add("y");
        // over 包装外部列表继续生效
        assertEquals("[x, y]", list.toString());
        // over 与外部视图等值
        assertTrue(list.equals(List.of("x", "y")));
    }

}
