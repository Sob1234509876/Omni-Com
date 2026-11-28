[English](README.md) | [简体中文](README_zh_CN.md)

# Omni Com Collection Library

Observable extensions of the Java collections framework and the foundation the Spring-Boot-based
Omni Com engine rewrite is built on: `OccObservableValue<V>` is a scalar value holder, and
`OccObservableCollection<E>`, `OccObservableSet<E>`, `OccObservableList<E>`, `OccObservableQueue<E>`
and `OccObservableMap<K,V>` extend their JDK counterparts and fire events for every real change.
The library is a thin decorator layer over any backing `java.util` collection; the JUnit 5 test
suite pins every documented behavior.

## Coordinates

| | |
| --- | --- |
| Gradle path | `:projects:oc:oc-collection-library` |
| Java module | `oc.projects.oc.collection.library` |
| Base package | `io.github.sob1234509876.oc.collection` |
| Group / version | `io.github.sob1234509876.oc` / `1.0a` |
| Build | `./gradlew :projects:oc:oc-collection-library:build` |
| Tests | `./gradlew :projects:oc:oc-collection-library:test` |

## What it gives you

Zero runtime dependencies. JetBrains annotations and Lombok are compile-time only.

- `Occ` — the entry factory: `list()` / `set()` / `map()` / `queue()` / `value(v)` back with
  `ArrayList` / `LinkedHashSet` / `LinkedHashMap` / `ArrayDeque` (deterministic insertion order);
  `overList(...)` / `overSet(...)` / `overMap(...)` / `overQueue(...)` wrap an existing collection —
  keep the backing collection private, mutations that bypass the wrapper fire no events; every shape
  also has an `unmodifiable(occ)` entry that returns a read-only view (wrapping an already
  unmodifiable instance returns it unchanged);
- each observable exposes its events as property getters — `getOnAdd()`, `getOnSet()`,
  `getOnRemove()`, `getOnPut()`, `getOnOffer()`, `getOnPoll()`. Every getter returns the same
  stable dispatcher instance for the lifetime of the collection, so a caller can hold the consumer
  and treat it as the event source;
- `subscribeOnAdd(...)` / `subscribeOnSet(...)` / `subscribeOnRemove(...)` / `subscribeOnPut(...)`
  / `subscribeOnOffer(...)` / `subscribeOnPoll(...)` register a listener and return an
  `OccSubscription` (`AutoCloseable`, `close()` idempotent, `isClosed()`); after the handle is
  closed the listener receives no further events of that kind.

### Event payloads

- `OccObservableCollection` / `OccObservableSet` — `getOnAdd(E)` / `getOnRemove(E)` carry the
  element;
- `OccObservableList` — `getOnAdd(index, element)` and `getOnSet(index, newElement)` carry the
  absolute index, `getOnRemove(index)` carries the index the removed element occupied at the moment
  of removal;
- `OccObservableMap` — `getOnPut(key, newValue)` fires for a brand new key and for an existing key
  whose value actually changed (both shapes share one hook), `getOnRemove(key, removedValue)`
  carries the removed value;
- `OccObservableQueue` — `getOnAdd(element)` fires when `add` succeeds, `getOnOffer(element)` when
  `offer` succeeds (neither fires the other's), `getOnPoll()` is payload-less and fires for every
  successful removal (`poll`, `remove`, `remove(Object)`, `iterator().remove()`, bulk removals,
  `clear`);
- `OccObservableValue` — `get()` answers `Optional<@Nullable V>`, `getOnSet(newValue)` carries the
  new value only.

## Events

1. Events are synchronous: they fire on the mutating thread, after the change has been applied
   (subscribers see the final state).
2. Listeners iterate over a snapshot of the registry: mutating the same collection from inside a
   listener is safe and deterministic (nested events fire immediately, depth first); closing a
   subscription from inside its own callback is safe.
3. Listeners on the same event fire in registration order.
4. Bulk operations fire one event per element in encounter order; there are no separate bulk
   events. `clear()` fires the remove event for every removed element and nothing else (there is no
   clear event); clearing an empty collection fires nothing.
5. Only real changes fire: adding an element a set already has, `put` with an equal value, `set`
   with an equal element, a refused `offer` and a failed `add` stay silent. Sequential removals
   (`removeIf`, `retainAll`, `removeAll`, iterator removal) announce the index each element
   occupied at the moment it was removed; `clear()` announces original indices in ascending order.
6. `equals`, `hashCode` and `toString` delegate to the backing collection, so the
   `List`/`Set`/`Map` contracts hold unchanged (`Queue` has no `equals`/`hashCode` contract; the
   decorator delegates there too).
7. Mutations through `subList()` are routed through the parent list, so subscribers receive the
   events with absolute parent indices; nested sub-lists behave the same. Structural mutation from
   inside a listener during `sort`/`replaceAll` may shorten the precomputed target positions and
   throw — the outcome is still deterministic.
8. The implementations are not thread safe: the engine uses a single world thread, and callers must
   mutate on that thread.
9. `unmodifiable` views throw `UnsupportedOperationException` for every mutation (including through
   iterators, `subList`, the map's collection views and `Entry.setValue`), but changes made through
   the original observable still fire on the view's subscriptions.

The decorators intercept every mutation path, including the ones plain wrappers usually miss:
`Iterator.remove`, `ListIterator.set/add`, `subList`, queue iterator removal, map
`keySet()`/`values()`/`entrySet()` views (iterator removal, `Entry.setValue`), and the whole
`putIfAbsent`/`compute`/`computeIfAbsent`/`computeIfPresent`/`merge`/`replace`/`remove(key,value)`/
`putAll`/`replaceAll` family all fire the same events as their direct counterparts.

## Tests

The former runnable self check (`CollectionCheck`, 127 assertions) was ported one-to-one to a JUnit
5 suite in `src/test/java`, one test class per domain (`OccValueTest`, `OccListTest`, `OccSetTest`,
`OccMapTest`, `OccSubscriptionTest`, `OccReentrancyTest`, `OccUnmodifiableTest`,
`OccContractTest`) plus the new `OccQueueTest` chapter for the queue contract. Run with
`./gradlew :projects:oc:oc-collection-library:test`.
