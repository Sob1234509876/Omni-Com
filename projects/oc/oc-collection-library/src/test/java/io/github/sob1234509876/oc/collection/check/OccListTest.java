package io.github.sob1234509876.oc.collection.check;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The list event sections of the former collection self check (direct events and every leak path),
 * ported to the index-carrying payload contract: add/set carry (index, element), remove carries the
 * index, and subList mutations announce themselves through the parent with absolute indices.
 */
@DisplayName("OccObservableList 增删改事件")
class OccListTest {

    @Test
    @DisplayName("add/set/remove 与批量操作的事件")
    void listEvents() {
        OccObservableList<String> list = Occ.list();
        List<String> events = new ArrayList<>();
        list.subscribeOnAdd((index, element) -> events.add("+" + index + ":" + element));
        list.subscribeOnSet((index, element) -> events.add("=" + index + ":" + element));
        list.subscribeOnRemove(index -> events.add("-" + index));

        list.add("a");
        // add 触发 onAdd（载荷是插入索引）
        assertEquals("[+0:a]", events.toString());

        list.add("b");
        list.addAll(List.of("c", "d"));
        // addAll 逐元素按序
        assertEquals("[+0:a, +1:b, +2:c, +3:d]", events.toString());
        events.clear();

        list.set(1, "x");
        // set 变更触发 onSet（载荷是新元素）
        assertEquals("[=1:x]", events.toString());
        list.set(1, "x");
        // set 相同元素不触发
        assertEquals("[=1:x]", events.toString());
        events.clear();

        list.remove("x");
        // remove(Object) 触发 onRemove（载荷是被移除的索引）
        assertEquals("[-1]", events.toString());
        list.remove(0);
        // remove(index) 触发 onRemove
        assertEquals("[-1, -0]", events.toString());
        events.clear();

        list.add("q");
        list.removeIf(element -> element.equals("q"));
        // removeIf 触发 onRemove
        assertEquals("[+2:q, -2]", events.toString());
        events.clear();

        list.addAll(List.of("m", "n", "o"));
        events.clear();
        list.removeAll(List.of("m", "o"));
        // removeAll 逐元素（载荷是移除那一刻的索引）
        assertEquals("[-2, -3]", events.toString());
        events.clear();
        list.retainAll(List.of("n"));
        // retainAll 移除不匹配
        assertEquals("[-0, -0]", events.toString());
        events.clear();
        list.retainAll(List.of("n", "k"));
        // retainAll 全保留不触发
        assertEquals("[]", events.toString());
        events.clear();
        list.retainAll(List.of("k"));
        // retainAll 移除其余
        assertEquals("[-0]", events.toString());
        events.clear();

        list.add(0, "z");
        // 指定位置 add 触发 onAdd
        assertEquals("[+0:z]", events.toString());
        events.clear();

        list.clear();
        // clear 逐元素 remove 事件（载荷是原始索引）
        assertEquals("[-0]", events.toString());
        events.clear();
        list.clear();
        // 空列表 clear 无事件
        assertEquals("[]", events.toString());

        OccObservableList<Integer> numbers = Occ.overList(new ArrayList<>(List.of(3, 1, 2)));
        List<String> sets = new ArrayList<>();
        numbers.subscribeOnSet((index, element) -> sets.add(index + ":" + element));
        numbers.sort(Comparator.naturalOrder());
        // sort 只对实际改变的位置触发
        assertEquals("[0:1, 1:2, 2:3]", sets.toString());
        sets.clear();
        numbers.replaceAll(number -> number * 10);
        // replaceAll 逐位置触发
        assertEquals("[0:10, 1:20, 2:30]", sets.toString());
        // replaceAll 落地
        assertEquals("[10, 20, 30]", numbers.toString());
    }

    @Test
    @DisplayName("迭代器与 listIterator 泄漏路径")
    void iteratorLeakPaths() {
        OccObservableList<String> list = Occ.list();
        List<String> events = new ArrayList<>();
        list.subscribeOnAdd((index, element) -> events.add("+" + index + ":" + element));
        list.subscribeOnSet((index, element) -> events.add("=" + index + ":" + element));
        list.subscribeOnRemove(index -> events.add("-" + index));
        list.addAll(List.of("a", "b", "c", "d"));
        events.clear();

        Iterator<String> iterator = list.iterator();
        iterator.next();
        iterator.remove();
        // iterator().remove() 触发 onRemove
        assertEquals("[-0]", events.toString());
        events.clear();

        ListIterator<String> forward = list.listIterator();
        forward.next();
        forward.set("x");
        // listIterator().set() 触发 onSet
        assertEquals("[=0:x]", events.toString());
        forward.add("y");
        // listIterator().add() 触发 onAdd（载荷是插入后的索引）
        assertEquals("[=0:x, +1:y]", events.toString());
        events.clear();

        ListIterator<String> backwards = list.listIterator(4);
        backwards.previous();
        backwards.remove();
        // 从尾部 listIterator().remove() 触发
        assertEquals("[-3]", events.toString());
        events.clear();
    }

    @Test
    @DisplayName("subList 视图：事件路由到父列表并用绝对索引")
    void subListRouting() {
        OccObservableList<String> list = Occ.list();
        List<String> events = new ArrayList<>();
        list.subscribeOnAdd((index, element) -> events.add("+" + index + ":" + element));
        list.subscribeOnSet((index, element) -> events.add("=" + index + ":" + element));
        list.subscribeOnRemove(index -> events.add("-" + index));
        list.addAll(List.of("a", "b", "c", "d"));
        events.clear();

        Iterator<String> iterator = list.iterator();
        iterator.next();
        iterator.remove();
        events.clear();

        ListIterator<String> forward = list.listIterator();
        forward.next();
        forward.set("x");
        forward.add("y");
        events.clear();

        ListIterator<String> backwards = list.listIterator(4);
        backwards.previous();
        backwards.remove();
        events.clear();

        List<String> sub = list.subList(1, 3);
        // subList 视图可读
        assertEquals("[y, c]", sub.toString());
        sub.add("s1");
        // subList add 触发父 onAdd（绝对索引）
        assertEquals("[+3:s1]", events.toString());
        events.clear();
        sub.set(0, "s0");
        // subList set 触发父 onSet（绝对索引）
        assertEquals("[=1:s0]", events.toString());
        events.clear();
        sub.remove(1);
        // subList remove 触发父 onRemove（绝对索引）
        assertEquals("[-2]", events.toString());
        events.clear();
        sub.clear();
        // subList clear 逐元素 remove 事件（随移除推进的绝对索引）
        assertEquals("[-1, -1]", events.toString());
        // 父列表随子视图清空
        assertEquals("[x]", list.toString());

        list.addAll(List.of("p", "q", "r"));
        events.clear();
        List<String> nested = list.subList(1, 4).subList(1, 3);
        Iterator<String> nestedIterator = nested.iterator();
        nestedIterator.next();
        nestedIterator.remove();
        // 嵌套 subList 迭代器 remove 经父触发
        assertEquals("[-2]", events.toString());
        // 嵌套视图父列表落地
        assertEquals("[x, p, r]", list.toString());
    }

}
