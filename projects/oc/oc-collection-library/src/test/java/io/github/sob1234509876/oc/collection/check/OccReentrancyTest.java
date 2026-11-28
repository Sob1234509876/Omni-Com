package io.github.sob1234509876.oc.collection.check;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.collection.OccObservableMap;
import io.github.sob1234509876.oc.collection.OccSubscription;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The re-entrancy section of the former collection self check: mutating the same collection from
 * inside a listener is safe and deterministic (nested events fire immediately, depth first), and
 * closing a subscription from inside its own callback works.
 */
@DisplayName("重入")
class OccReentrancyTest {

    @Test
    @DisplayName("监听器内再改集合安全且嵌套触发、监听器内关闭自身")
    void listReentrancy() {
        OccObservableList<String> list = Occ.list();
        List<String> events = new ArrayList<>();
        list.subscribeOnAdd((index, element) -> events.add("+" + element));
        list.subscribeOnRemove(index -> events.add("-" + index));
        boolean[] guard = {false};
        list.subscribeOnAdd((index, element) -> {
            if (!guard[0]) {
                guard[0] = true;
                list.add("auto");
            }
        });
        list.add("a");
        // 监听器内再改列表安全且嵌套触发
        assertEquals("[+a, +auto]", events.toString());
        // 重入修改落地
        assertEquals("[a, auto]", list.toString());

        events.clear();
        OccSubscription[] handle = new OccSubscription[1];
        handle[0] = list.subscribeOnAdd((index, element) -> {
            events.add("once:" + element);
            handle[0].close();
        });
        list.add("b");
        // 监听器内关闭自身不再触发后续
        assertEquals("[+b, once:b]", events.toString());
        list.add("c");
        // 关闭后其余监听器照常
        assertEquals("[+b, once:b, +c]", events.toString());
    }

    @Test
    @DisplayName("map 监听器内再 put 嵌套触发")
    void mapReentrancy() {
        OccObservableMap<String, Integer> map = Occ.map();
        List<String> mapEvents = new ArrayList<>();
        map.subscribeOnPut((key, value) -> mapEvents.add("+" + key + "=" + value));
        map.subscribeOnPut((key, value) -> {
            if (key.equals("seed") && !map.containsKey("grown")) {
                map.put("grown", value);
            }
        });
        map.put("seed", 7);
        // map 监听器内再 put 嵌套触发
        assertEquals("[+seed=7, +grown=7]", mapEvents.toString());
    }

}
