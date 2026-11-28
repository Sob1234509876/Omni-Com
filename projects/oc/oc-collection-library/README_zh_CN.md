[English](README.md) | 简体中文

# Omni Com 集合库

Java 集合框架的可观察扩展，也是基于 Spring Boot 的 Omni Com 引擎重写的基石：`OccObservableValue<V>`
是标量值持有者，`OccObservableCollection<E>`、`OccObservableSet<E>`、`OccObservableList<E>`、
`OccObservableQueue<E>` 与 `OccObservableMap<K,V>` 扩展各自的 JDK 对应类型，并为每一次真实变更触发
事件。这个库是任意 `java.util` 底层集合之上的一层薄装饰器；JUnit 5 测试套件把每一处有文档记载的行为
都固定下来。

## 坐标

| | |
| --- | --- |
| Gradle 路径 | `:projects:oc:oc-collection-library` |
| Java 模块 | `oc.projects.oc.collection.library` |
| 基础包 | `io.github.sob1234509876.oc.collection` |
| 组 / 版本 | `io.github.sob1234509876.oc` / `1.0a` |
| 构建 | `./gradlew :projects:oc:oc-collection-library:build` |
| 测试 | `./gradlew :projects:oc:oc-collection-library:test` |

## 它提供什么

零运行时依赖；JetBrains annotations 与 Lombok 仅为编译期。

- `Occ` —— 入口工厂：`list()` / `set()` / `map()` / `queue()` / `value(v)` 分别以 `ArrayList` /
  `LinkedHashSet` / `LinkedHashMap` / `ArrayDeque` 为底座（插入顺序确定）；`overList(...)` /
  `overSet(...)` / `overMap(...)` / `overQueue(...)` 包装既有集合——底层集合须保持私有，绕过包装器的
  变更不触发事件；每种类型还提供 `unmodifiable(occ)` 入口，返回只读视图（包装已经不可变的实例时
  原样返回）；
- 每个可观察类型把事件暴露为属性 getter——`getOnAdd()`、`getOnSet()`、`getOnRemove()`、
  `getOnPut()`、`getOnOffer()`、`getOnPoll()`。每个 getter 在集合的一生中返回同一个稳定的分发器
  实例，调用方可以把它当作事件源长期持有；
- `subscribeOnAdd(...)` / `subscribeOnSet(...)` / `subscribeOnRemove(...)` / `subscribeOnPut(...)`
  / `subscribeOnOffer(...)` / `subscribeOnPoll(...)` 注册监听器并返回一个 `OccSubscription`
  （`AutoCloseable`，`close()` 幂等，`isClosed()`）；句柄关闭后该监听器不再收到这类事件。

### 事件载荷

- `OccObservableCollection` / `OccObservableSet` —— `getOnAdd(E)` / `getOnRemove(E)` 携带元素；
- `OccObservableList` —— `getOnAdd(index, element)` 与 `getOnSet(index, 新元素)` 携带绝对索引，
  `getOnRemove(index)` 携带被移除元素在被移除那一刻占用的索引；
- `OccObservableMap` —— `getOnPut(key, 新值)` 对全新键和真实覆盖既有键都触发（两种变化共用一个
  钩子），`getOnRemove(key, 被移除的旧值)` 携带被移除的值；
- `OccObservableQueue` —— `add` 成功触发 `getOnAdd(element)`，`offer` 成功触发
  `getOnOffer(element)`（互不触发对方的钩子），`getOnPoll()` 无载荷，对每一次成功移除触发
  （`poll`、`remove`、`remove(Object)`、`iterator().remove()`、批量移除、`clear`）；
- `OccObservableValue` —— `get()` 返回 `Optional<@Nullable V>`，`getOnSet(新值)` 只携带新值。

## 事件

1. 事件是同步的：它们在执行变更的线程上、变更应用完成之后触发（订阅者看到的是最终状态）。
2. 监听器遍历的是注册表的快照：在监听器内部再变更同一个集合是安全且确定的（嵌套事件立即触发、
   深度优先）；在自己的回调内部关闭某个订阅也是安全的。
3. 同一个事件上的监听器按注册顺序触发。
4. 批量操作按遇到顺序对每个元素各触发一个事件；没有单独的批量事件。`clear()` 对每个被移除的元素
   触发一次 remove 事件，再无其它（没有 clear 事件）；清空空集合不触发任何事件。
5. 只有真实变更才触发：添加集合已有的元素、以相等的值 `put`、以相等的元素 `set`、被拒绝的
   `offer`、失败的 `add`，都保持沉默。逐个移除（`removeIf`、`retainAll`、`removeAll`、迭代器
   删除）宣告的是每个元素被移除那一刻的索引；`clear()` 按升序宣告原始索引。
6. `equals`、`hashCode` 与 `toString` 委托给底层集合，因此 `List`/`Set`/`Map` 契约原样成立
   （`Queue` 没有 `equals`/`hashCode` 契约，装饰器同样直接委托）。
7. 通过 `subList()` 进行的变更会被路由到父列表，订阅者收到的事件携带父列表的绝对索引；嵌套子列表
   同理。在 `sort`/`replaceAll` 期间从监听器内部做结构性变更，可能缩短预先计算好的目标位置并抛出
   异常——结果仍然是确定的。
8. 这些实现不是线程安全的：引擎使用单一世界线程，调用方必须在该线程上做变更。
9. `unmodifiable` 视图对每一次变更都抛出 `UnsupportedOperationException`（包括迭代器、`subList`、
   map 的集合视图与 `Entry.setValue`），但通过原可观察对象做出的变更仍会在视图的订阅上触发事件。

这些装饰器拦截每一条变更路径，包括普通包装器通常会漏掉的那些：`Iterator.remove`、
`ListIterator.set/add`、`subList`、队列迭代器删除、映射的 `keySet()`/`values()`/`entrySet()` 视图
（迭代器删除、`Entry.setValue`），以及整个
`putIfAbsent`/`compute`/`computeIfAbsent`/`computeIfPresent`/`merge`/`replace`/`remove(key,value)`/
`putAll`/`replaceAll` 家族——它们触发的事件与对应的直接操作完全相同。

## 测试

旧的可运行自检（`CollectionCheck`，127 项断言）已按新契约一比一迁移为 `src/test/java` 下的 JUnit 5
套件：一个域一个测试类（`OccValueTest`、`OccListTest`、`OccSetTest`、`OccMapTest`、
`OccSubscriptionTest`、`OccReentrancyTest`、`OccUnmodifiableTest`、`OccContractTest`），另加队列
契约的全新章节 `OccQueueTest`。运行方式：
`./gradlew :projects:oc:oc-collection-library:test`。
