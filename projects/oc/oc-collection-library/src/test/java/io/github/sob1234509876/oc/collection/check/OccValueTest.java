package io.github.sob1234509876.oc.collection.check;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableValue;
import io.github.sob1234509876.oc.collection.OccSubscription;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The scalar value container section of the former collection self check, ported to the
 * {@code getOnSet()}/subscribe contract: the payload carries the new value only and {@code get()}
 * answers an {@link Optional}.
 */
@DisplayName("OccObservableValue 值容器")
class OccValueTest {

    @Test
    @DisplayName("初值、抑制、置 null 与订阅生命周期")
    void valueLifecycle() {
        OccObservableValue<String> value = Occ.value("a");
        List<String> events = new ArrayList<>();
        OccSubscription subscription = value.subscribeOnSet(newValue -> events.add(String.valueOf(newValue)));

        // 初值可读
        assertEquals(Optional.of("a"), value.get());

        value.set("a");
        // 相同值不触发
        assertEquals("[]", events.toString());

        value.set("b");
        // 变化触发 onSet（载荷是新值）
        assertEquals("[b]", events.toString());

        value.set(null);
        // 置 null 也触发
        assertEquals("[b, null]", events.toString());

        value.set(null);
        // null 相同不触发
        assertEquals("[b, null]", events.toString());

        subscription.close();
        value.set("c");
        // 关闭后不再触发
        assertEquals("[b, null]", events.toString());
        // isClosed 为真
        assertTrue(subscription.isClosed());

        OccSubscription counted = value.subscribeOnSet(newValue -> {
        });
        counted.close();
        counted.close();
        // close 幂等（重复 close 安全）
        assertTrue(counted.isClosed());
    }

    @Test
    @DisplayName("不可变视图：set 被拒且订阅仍收到源头事件")
    void unmodifiableView() {
        OccObservableValue<String> value = Occ.value("a");
        value.set("c");
        OccObservableValue<String> readOnly = Occ.unmodifiable(value);

        // 不可变视图 set 被拒
        assertThrows(UnsupportedOperationException.class, () -> readOnly.set("d"));
        // 被拒后值不变
        assertEquals(Optional.of("c"), readOnly.get());

        List<String> viewEvents = new ArrayList<>();
        OccSubscription viewSubscription = readOnly.subscribeOnSet(newValue -> viewEvents.add(String.valueOf(newValue)));
        value.set("d");
        // 视图订阅仍收到源头事件
        assertEquals("[d]", viewEvents.toString());
        viewSubscription.close();
    }

}
