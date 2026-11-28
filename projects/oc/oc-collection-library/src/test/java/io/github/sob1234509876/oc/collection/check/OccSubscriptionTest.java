package io.github.sob1234509876.oc.collection.check;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.collection.OccSubscription;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * The subscription handle section of the former collection self check: registration order,
 * independent handles, idempotent close.
 */
@DisplayName("订阅句柄")
class OccSubscriptionTest {

    @Test
    @DisplayName("多监听器按注册顺序、单关闭与幂等 close")
    void subscriptionSemantics() {
        OccObservableList<String> list = Occ.list();
        List<String> order = new ArrayList<>();
        OccSubscription first = list.subscribeOnAdd((index, element) -> order.add("first:" + element));
        OccSubscription second = list.subscribeOnAdd((index, element) -> order.add("second:" + element));
        OccSubscription third = list.subscribeOnAdd((index, element) -> order.add("third:" + element));
        list.add("a");
        // 多监听器按注册顺序
        assertEquals("[first:a, second:a, third:a]", order.toString());
        // isClosed 初值为假
        assertFalse(first.isClosed());
        second.close();
        list.add("b");
        // 单个关闭不影响其余
        assertEquals("[first:a, second:a, third:a, first:b, third:b]", order.toString());
        second.close();
        // 重复 close 不再注销
        assertEquals("[first:a, second:a, third:a, first:b, third:b]", order.toString());
        first.close();
        third.close();
        list.add("c");
        // 全部关闭后无事件
        assertEquals("[first:a, second:a, third:a, first:b, third:b]", order.toString());
    }

}
