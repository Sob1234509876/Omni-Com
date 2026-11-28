package io.github.sob1234509876.oc.collection.check;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.collection.OccObservableMap;
import io.github.sob1234509876.oc.collection.OccObservableSet;
import io.github.sob1234509876.oc.collection.OccSubscription;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The unmodifiable view sections of the former collection self check: every mutation throws
 * (including through iterators, subList and the map's collection views), reads pass through and
 * subscriptions registered on the view still receive the source's events.
 */
@DisplayName("不可变视图")
class OccUnmodifiableTest {

    @Test
    @DisplayName("不可变列表：写拒绝、读透传与订阅透传")
    void unmodifiableList() {
        OccObservableList<String> list = Occ.list();
        list.addAll(List.of("a", "b"));
        OccObservableList<String> readOnly = Occ.unmodifiable(list);

        // 不可变列表 add 被拒
        assertThrows(UnsupportedOperationException.class, () -> readOnly.add("c"));
        // 不可变列表 remove 被拒
        assertThrows(UnsupportedOperationException.class, () -> readOnly.remove("a"));
        // 不可变列表 set 被拒
        assertThrows(UnsupportedOperationException.class, () -> readOnly.set(0, "z"));
        // 不可变列表 clear 被拒
        assertThrows(UnsupportedOperationException.class, readOnly::clear);
        // 不可变列表迭代器 remove 被拒
        assertThrows(UnsupportedOperationException.class, () -> {
            Iterator<String> iterator = readOnly.iterator();
            iterator.next();
            iterator.remove();
        });
        // 不可变列表 subList 变更被拒
        assertThrows(UnsupportedOperationException.class, () -> readOnly.subList(0, 1).clear());
        // 不可变列表读透传
        assertEquals("[a, b]", readOnly.toString());

        List<String> viewEvents = new ArrayList<>();
        OccSubscription viewAdd = readOnly.subscribeOnAdd((index, element) -> viewEvents.add("+" + element));
        list.add("c");
        // 源头变更经视图订阅透传
        assertEquals("[+c]", viewEvents.toString());
        viewAdd.close();
    }

    @Test
    @DisplayName("不可变 set：写拒绝")
    void unmodifiableSet() {
        OccObservableSet<String> set = Occ.set();
        set.addAll(List.of("a", "b"));
        OccObservableSet<String> readOnlySet = Occ.unmodifiable(set);

        // 不可变 set add 被拒
        assertThrows(UnsupportedOperationException.class, () -> readOnlySet.add("z"));
        // 不可变 set 迭代器 remove 被拒
        assertThrows(UnsupportedOperationException.class, () -> {
            Iterator<String> iterator = readOnlySet.iterator();
            iterator.next();
            iterator.remove();
        });
    }

    @Test
    @DisplayName("不可变 map：写拒绝（含集合视图）与订阅透传")
    void unmodifiableMap() {
        OccObservableMap<String, Integer> map = Occ.map();
        map.put("a", 1);
        OccObservableMap<String, Integer> readOnlyMap = Occ.unmodifiable(map);

        // 不可变 map put 被拒
        assertThrows(UnsupportedOperationException.class, () -> readOnlyMap.put("z", 1));
        // 不可变 map remove 被拒
        assertThrows(UnsupportedOperationException.class, () -> readOnlyMap.remove("a"));
        // 不可变 map keySet remove 被拒
        assertThrows(UnsupportedOperationException.class, () -> readOnlyMap.keySet().remove("a"));
        // 不可变 map values remove 被拒
        assertThrows(UnsupportedOperationException.class, () -> readOnlyMap.values().remove(1));
        // 不可变 map entrySet 迭代器 remove 被拒
        assertThrows(UnsupportedOperationException.class, () -> {
            Iterator<Map.Entry<String, Integer>> iterator = readOnlyMap.entrySet().iterator();
            iterator.next();
            iterator.remove();
        });
        // 不可变 map entry setValue 被拒
        assertThrows(UnsupportedOperationException.class, () -> {
            for (Map.Entry<String, Integer> entry : readOnlyMap.entrySet()) {
                entry.setValue(99);
            }
        });

        List<String> mapViewEvents = new ArrayList<>();
        OccSubscription mapViewAdd = readOnlyMap.subscribeOnPut((key, value) -> mapViewEvents.add("+" + key));
        map.put("d", 4);
        // 不可变 map 订阅透传源头事件
        assertEquals("[+d]", mapViewEvents.toString());
        mapViewAdd.close();
    }

}
