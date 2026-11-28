package io.github.sob1234509876.oc.collection.check;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The set event section of the former collection self check, ported one-to-one: only real changes
 * fire, bulk operations fire per element in encounter order, clear() is announced as per-element
 * removes (the new event surface has no separate clear event).
 */
@DisplayName("OccObservableSet 事件")
class OccSetTest {

    @Test
    @DisplayName("add/remove 抑制、批量与迭代器泄漏路径")
    void setEvents() {
        OccObservableSet<String> set = Occ.set();
        List<String> events = new ArrayList<>();
        set.subscribeOnAdd(element -> events.add("+" + element));
        set.subscribeOnRemove(element -> events.add("-" + element));

        set.add("a");
        // set add 触发 onAdd
        assertEquals("[+a]", events.toString());
        set.add("a");
        // 重复 add 不触发
        assertEquals("[+a]", events.toString());
        events.clear();

        set.addAll(List.of("b", "a", "c"));
        // addAll 只对新增触发
        assertEquals("[+b, +c]", events.toString());
        events.clear();

        set.remove("b");
        // remove 触发 onRemove
        assertEquals("[-b]", events.toString());
        set.remove("b");
        // remove 不存在不触发
        assertEquals("[-b]", events.toString());
        events.clear();

        set.removeIf(element -> element.equals("c"));
        // removeIf 触发
        assertEquals("[-c]", events.toString());
        events.clear();

        set.retainAll(List.of("a", "z"));
        // retainAll 无移除不触发
        assertEquals("[]", events.toString());
        events.clear();

        set.retainAll(List.of("z"));
        // retainAll 移除触发
        assertEquals("[-a]", events.toString());
        events.clear();

        set.add("k");
        set.add("m");
        events.clear();
        set.clear();
        // clear 逐元素 remove 事件
        assertEquals("[-k, -m]", events.toString());
        events.clear();

        set.add("j");
        events.clear();
        Iterator<String> iterator = set.iterator();
        iterator.next();
        iterator.remove();
        // iterator().remove() 触发 onRemove
        assertEquals("[-j]", events.toString());
    }

}
