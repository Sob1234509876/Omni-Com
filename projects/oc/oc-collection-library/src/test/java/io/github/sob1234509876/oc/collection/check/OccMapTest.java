package io.github.sob1234509876.oc.collection.check;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The map event and view sections of the former collection self check, ported to the merged put
 * hook: new keys and real overwrites both fire getOnPut with the new value, removals carry the
 * removed value, and no separate clear/update events exist any more.
 */
@DisplayName("OccObservableMap 事件与视图")
class OccMapTest {

    @Test
    @DisplayName("put/remove 事件、compute 家族与视图泄漏路径")
    void mapEvents() {
        OccObservableMap<String, Integer> map = Occ.map();
        List<String> events = new ArrayList<>();
        map.subscribeOnPut((key, value) -> events.add("+" + key + "=" + value));
        map.subscribeOnRemove((key, value) -> events.add("-" + key + "=" + value));

        map.put("a", 1);
        // put 新键触发 onPut
        assertEquals("[+a=1]", events.toString());
        map.put("a", 1);
        // put 相同值不触发
        assertEquals("[+a=1]", events.toString());
        map.put("a", 2);
        // put 覆盖触发 onPut（载荷是覆盖后的新值）
        assertEquals("[+a=1, +a=2]", events.toString());
        events.clear();

        // put 返回旧值
        assertEquals(Integer.valueOf(2), map.put("a", 3));
        events.clear();

        map.put("b", 9);
        map.remove("b");
        // remove 触发 onRemove 带旧值
        assertEquals("[+b=9, -b=9]", events.toString());
        events.clear();

        map.putIfAbsent("a", 5);
        // putIfAbsent 已存在不触发
        assertEquals("[]", events.toString());
        // putIfAbsent 已存在返回现值
        assertEquals(Integer.valueOf(3), map.putIfAbsent("a", 5));
        map.putIfAbsent("c", 7);
        // putIfAbsent 新键触发 onPut
        assertEquals("[+c=7]", events.toString());
        events.clear();

        map.compute("a", (key, value) -> null);
        // compute 映射为 null 触发 onRemove
        assertEquals("[-a=3]", events.toString());
        // compute 删除后键不存在
        assertFalse(map.containsKey("a"));
        events.clear();

        map.put("d", 1);
        map.compute("d", (key, value) -> value + 10);
        // compute 更新触发 onPut
        assertEquals("[+d=1, +d=11]", events.toString());
        events.clear();

        map.computeIfAbsent("e", key -> 42);
        // computeIfAbsent 新键触发 onPut
        assertEquals("[+e=42]", events.toString());
        events.clear();
        map.computeIfAbsent("e", key -> 99);
        // computeIfAbsent 已存在不触发
        assertEquals("[]", events.toString());
        // computeIfAbsent 已存在不重算
        assertEquals(Integer.valueOf(42), map.get("e"));
        events.clear();

        map.computeIfPresent("e", (key, value) -> null);
        // computeIfPresent 映射 null 触发 onRemove
        assertEquals("[-e=42]", events.toString());
        events.clear();

        map.merge("f", 1, Integer::sum);
        // merge 新键触发 onPut
        assertEquals("[+f=1]", events.toString());
        events.clear();
        map.merge("f", 2, Integer::sum);
        // merge 重映射触发 onPut（载荷是重映射后的新值）
        assertEquals("[+f=3]", events.toString());
        events.clear();
        map.merge("f", 5, (oldValue, value) -> null);
        // merge 重映射 null 触发 onRemove
        assertEquals("[-f=3]", events.toString());
        events.clear();

        map.put("g", 1);
        events.clear();
        map.replace("g", 4);
        // replace 更新触发 onPut
        assertEquals("[+g=4]", events.toString());
        events.clear();
        // replace 不存在的键返回 null
        assertNull(map.replace("zz", 4));
        // replace 不存在的键不触发
        assertEquals("[]", events.toString());
        map.replace("g", 4, 6);
        // replace(k,old,new) 成功触发 onPut
        assertEquals("[+g=6]", events.toString());
        // replace(k,old,new) 不匹配返回 false
        assertFalse(map.replace("g", 999, 7));
        events.clear();

        map.put("h", 2);
        events.clear();
        map.remove("h", 2);
        // remove(k,v) 匹配触发 onRemove
        assertEquals("[-h=2]", events.toString());
        events.clear();
        map.put("h", 2);
        events.clear();
        map.remove("h", 5);
        // remove(k,v) 不匹配不触发
        assertEquals("[]", events.toString());
        events.clear();

        map.putAll(Map.of("i", 8));
        // putAll 逐条目触发
        assertEquals("[+i=8]", events.toString());
        events.clear();

        map.put("j", 5);
        events.clear();
        map.replaceAll((key, value) -> value * 2);
        // replaceAll 对每条目触发 onPut（载荷是替换后的新值）
        assertEquals("[+c=14, +d=22, +g=12, +h=4, +i=16, +j=10]", events.toString());
        events.clear();

        map.put("k1", 1);
        map.put("k2", 2);
        events.clear();

        map.keySet().remove("k1");
        // keySet().remove 触发 onRemove
        assertEquals("[-k1=1]", events.toString());
        events.clear();

        map.values().remove(2);
        // values().remove 触发 onRemove 带键
        assertEquals("[-k2=2]", events.toString());
        events.clear();

        map.put("k3", 3);
        events.clear();

        Iterator<Map.Entry<String, Integer>> entryIterator = map.entrySet().iterator();
        entryIterator.next();
        entryIterator.remove();
        // entrySet 迭代器 remove 触发 onRemove
        assertEquals("[-c=14]", events.toString());
        events.clear();

        for (Map.Entry<String, Integer> entry : map.entrySet()) {
            if (entry.getKey().equals("j")) {
                entry.setValue(20);
            }
        }
        // entry.setValue 触发 onPut（路由回 put，载荷是新值）
        assertEquals("[+j=20]", events.toString());
        events.clear();

        // entrySet().remove 按条目等值删除
        assertTrue(map.entrySet().remove(Map.entry("j", 20)));
        // entrySet().remove 触发 onRemove
        assertEquals("[-j=20]", events.toString());
        events.clear();

        map.keySet().removeIf(key -> key.equals("k3"));
        // keySet().removeIf 触发 onRemove
        assertEquals("[-k3=3]", events.toString());
        events.clear();

        map.put("v1", 5);
        map.put("v2", 6);
        events.clear();
        map.values().removeIf(value -> value.equals(5));
        // values().removeIf 触发 onRemove
        assertEquals("[-v1=5]", events.toString());
        events.clear();

        // keySet().add 被拒
        assertThrows(UnsupportedOperationException.class, () -> map.keySet().add("nope"));
        // values().add 被拒
        assertThrows(UnsupportedOperationException.class, () -> map.values().add(1));
        // entrySet().add 被拒
        assertThrows(UnsupportedOperationException.class, () -> map.entrySet().add(Map.entry("nope", 1)));

        map.put("m1", 1);
        map.put("m2", 2);
        events.clear();
        map.clear();
        // clear 逐条目 remove 事件
        assertEquals("[-d=22, -g=12, -h=4, -i=16, -v2=6, -m1=1, -m2=2]", events.toString());
    }

}
