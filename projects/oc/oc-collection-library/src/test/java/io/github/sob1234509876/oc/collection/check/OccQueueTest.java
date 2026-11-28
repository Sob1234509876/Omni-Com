package io.github.sob1234509876.oc.collection.check;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableQueue;
import io.github.sob1234509876.oc.collection.OccSubscription;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.concurrent.LinkedBlockingQueue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The queue section, new in the subscribe contract (the former self check had no queue): add and
 * offer fire their own events and never each other's, every successful removal follows the poll
 * semantics, peek/element stay silent, and a refused insertion changes nothing.
 */
@DisplayName("OccObservableQueue 事件")
class OccQueueTest {

    private static List<String> recording(OccObservableQueue<String> queue) {
        List<String> events = new ArrayList<>();
        queue.subscribeOnAdd(element -> events.add("+" + element));
        queue.subscribeOnOffer(element -> events.add(">" + element));
        queue.subscribeOnPoll(() -> events.add("poll"));
        return events;
    }

    @Test
    @DisplayName("add 触发 onAdd、offer 触发 onOffer，互不串扰")
    void insertionEvents() {
        OccObservableQueue<String> queue = Occ.queue();
        List<String> events = recording(queue);

        queue.add("a");
        // add 触发 onAdd（不触发 onOffer）
        assertEquals("[+a]", events.toString());
        events.clear();

        queue.offer("b");
        // offer 触发 onOffer（不触发 onAdd）
        assertEquals("[>b]", events.toString());
        events.clear();

        queue.addAll(List.of("c", "d"));
        // addAll 走 add 语义，逐元素触发 onAdd
        assertEquals("[+c, +d]", events.toString());
    }

    @Test
    @DisplayName("容量受限队列：被拒的插入不触发任何事件")
    void refusedInsertionStaysSilent() {
        OccObservableQueue<String> bounded = Occ.overQueue(new LinkedBlockingQueue<>(1));
        List<String> events = recording(bounded);

        assertTrue(bounded.offer("x"));
        assertEquals("[>x]", events.toString());
        events.clear();

        // offer 失败不触发
        assertFalse(bounded.offer("y"));
        assertEquals("[]", events.toString());

        // add 失败抛出且不触发
        assertThrows(IllegalStateException.class, () -> bounded.add("y"));
        assertEquals("[]", events.toString());
    }

    @Test
    @DisplayName("poll/remove 的 poll 语义、空队列静默、peek/element 无事件")
    void removalEvents() {
        OccObservableQueue<String> queue = Occ.queue();
        List<String> events = recording(queue);
        queue.addAll(List.of("a", "b"));
        events.clear();

        // peek/element 无事件
        assertEquals("a", queue.peek());
        assertEquals("a", queue.element());
        assertEquals("[]", events.toString());

        // poll 触发 onPoll
        assertEquals("a", queue.poll());
        assertEquals("[poll]", events.toString());

        // remove() 触发 onPoll
        assertEquals("b", queue.remove());
        assertEquals("[poll, poll]", events.toString());
        events.clear();

        // 空 poll 返回 null 不触发
        assertNull(queue.poll());
        assertEquals("[]", events.toString());

        // 空 remove 抛出且不触发
        assertThrows(NoSuchElementException.class, queue::remove);
        assertEquals("[]", events.toString());
    }

    @Test
    @DisplayName("remove(Object) 与迭代器 remove 走 poll 语义")
    void removeByObjectAndIterator() {
        OccObservableQueue<String> queue = Occ.queue();
        List<String> events = recording(queue);
        queue.addAll(List.of("a", "b", "c"));
        events.clear();

        assertTrue(queue.remove("b"));
        // remove(Object) 触发 onPoll
        assertEquals("[poll]", events.toString());
        events.clear();

        assertFalse(queue.remove("b"));
        // remove(Object) 不存在不触发
        assertEquals("[]", events.toString());
        events.clear();

        Iterator<String> iterator = queue.iterator();
        iterator.next();
        iterator.remove();
        // iterator().remove() 触发 onPoll
        assertEquals("[poll]", events.toString());
    }

    @Test
    @DisplayName("批量移除逐元素、clear 逐元素、空队列 clear 无事件")
    void bulkRemoval() {
        OccObservableQueue<String> queue = Occ.queue();
        List<String> events = recording(queue);
        queue.addAll(List.of("a", "b", "c"));
        events.clear();

        assertTrue(queue.removeIf(element -> element.equals("b")));
        // removeIf 逐元素触发 onPoll
        assertEquals("[poll]", events.toString());
        events.clear();

        assertTrue(queue.removeAll(List.of("a", "z")));
        // removeAll 只对实际移除的元素触发
        assertEquals("[poll]", events.toString());
        events.clear();

        queue.addAll(List.of("x", "y"));
        events.clear();
        assertTrue(queue.retainAll(List.of("x")));
        // retainAll 移除不匹配
        assertEquals("[poll, poll]", events.toString());
        events.clear();

        assertFalse(queue.retainAll(List.of("x")));
        // retainAll 全保留不触发
        assertEquals("[]", events.toString());
        events.clear();

        queue.clear();
        // clear 逐元素 poll 事件
        assertEquals("[poll]", events.toString());
        events.clear();

        queue.clear();
        // 空队列 clear 无事件
        assertEquals("[]", events.toString());
    }

    @Test
    @DisplayName("toString 委托底层队列")
    void delegation() {
        OccObservableQueue<String> queue = Occ.queue();
        queue.addAll(List.of("a", "b"));
        // toString 委托
        assertEquals("[a, b]", queue.toString());
        // 内容与插入序一致（Queue/Collection 没有 equals 契约，实现按底层队列委托）
        assertEquals(List.of("a", "b"), List.copyOf(queue));
    }

    @Test
    @DisplayName("不可变 queue：写拒绝、读透传与订阅透传")
    void unmodifiableView() {
        OccObservableQueue<String> queue = Occ.queue();
        OccObservableQueue<String> readOnly = Occ.unmodifiable(queue);

        // 不可变 queue add 被拒
        assertThrows(UnsupportedOperationException.class, () -> readOnly.add("a"));
        // 不可变 queue offer 被拒
        assertThrows(UnsupportedOperationException.class, () -> readOnly.offer("a"));
        // 不可变 queue poll 被拒
        assertThrows(UnsupportedOperationException.class, readOnly::poll);
        // 不可变 queue 读透传（源头为空）
        assertEquals("[]", readOnly.toString());

        queue.add("a");
        // 不可变 queue 迭代器 remove 被拒
        assertThrows(UnsupportedOperationException.class, () -> {
            Iterator<String> iterator = readOnly.iterator();
            iterator.next();
            iterator.remove();
        });
        List<String> viewEvents = new ArrayList<>();
        OccSubscription viewAdd = readOnly.subscribeOnAdd(element -> viewEvents.add("+" + element));
        OccSubscription viewPoll = readOnly.subscribeOnPoll(() -> viewEvents.add("poll"));
        queue.add("b");
        queue.remove();
        // 源头变更经视图订阅透传
        assertEquals("[+b, poll]", viewEvents.toString());
        viewAdd.close();
        viewPoll.close();
    }

}
