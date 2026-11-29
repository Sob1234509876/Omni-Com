package io.github.sob1234509876.oc.collection;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Decorator over any backing {@link Set}: every mutation path that actually changes the set fires
 * an add or remove event, including the leak paths plain wrappers miss ({@code Iterator.remove},
 * bulk removals, {@code clear}). Each event has its own listener registry plus one stable
 * dispatcher instance, so {@code getOnAdd()}/{@code getOnRemove()} always return the same
 * consumers while {@code subscribeOnXxx} operates the registries.
 */
@SuppressWarnings("EqualsDoesntCheckParameterClass")
@RequiredArgsConstructor
class DefaultOccObservableSet<E> implements OccObservableSet<E> {

    @NonNull
    private final Set<E> backing;

    private final List<Consumer<? super E>> addListeners = new ArrayList<>();
    private final List<Consumer<? super E>> removeListeners = new ArrayList<>();

    private final Consumer<E> addDispatcher = element -> {
        // Snapshot before dispatch: re-entrant mutation from inside a listener is safe and
        // deterministic (nested events fire immediately, depth first).
        for (Consumer<? super E> listener : new ArrayList<>(addListeners)) {
            listener.accept(element);
        }
    };
    private final Consumer<E> removeDispatcher = element -> {
        for (Consumer<? super E> listener : new ArrayList<>(removeListeners)) {
            listener.accept(element);
        }
    };

    @Override
    public int size() {
        return backing.size();
    }

    @Override
    public boolean isEmpty() {
        return backing.isEmpty();
    }

    @Override
    public boolean contains(Object o) {
        return backing.contains(o);
    }

    @Override
    public Iterator<E> iterator() {
        return new ObservableSetIterator(backing.iterator());
    }

    @Override
    public Object[] toArray() {
        return backing.toArray();
    }

    @Override
    public <T> T[] toArray(T[] a) {
        return backing.toArray(a);
    }

    @Override
    public boolean add(E element) {
        boolean added = backing.add(element);
        // A set is change-based: adding an element it already has stays silent.
        if (added) {
            addDispatcher.accept(element);
        }
        return added;
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean remove(Object o) {
        boolean removed = backing.remove(o);
        if (removed) {
            removeDispatcher.accept((E) o);
        }
        return removed;
    }

    @Override
    public boolean containsAll(Collection<?> c) {
        return backing.containsAll(c);
    }

    @Override
    public boolean addAll(Collection<? extends E> c) {
        // Bulk operations fire per element in encounter order; there are no bulk events.
        boolean changed = false;
        for (E element : c) {
            changed |= add(element);
        }
        return changed;
    }

    @Override
    public boolean retainAll(Collection<?> c) {
        return removeIf(element -> !c.contains(element));
    }

    @Override
    public boolean removeAll(Collection<?> c) {
        return removeIf(c::contains);
    }

    @Override
    public boolean removeIf(Predicate<? super E> filter) {
        // The backing iterator removes directly; each removal is announced explicitly so the
        // event order matches the removal order.
        boolean changed = false;
        Iterator<E> iterator = backing.iterator();
        while (iterator.hasNext()) {
            E element = iterator.next();
            if (filter.test(element)) {
                iterator.remove();
                removeDispatcher.accept(element);
                changed = true;
            }
        }
        return changed;
    }

    @Override
    public void clear() {
        if (backing.isEmpty()) {
            return;
        }
        // Snapshot first, then clear, then announce: subscribers see the final (empty) state and
        // get the removed elements in encounter order.
        List<E> removed = new ArrayList<>(backing);
        backing.clear();
        for (E element : removed) {
            removeDispatcher.accept(element);
        }
    }

    @Override
    public boolean equals(Object obj) {
        return backing.equals(obj);
    }

    @Override
    public int hashCode() {
        return backing.hashCode();
    }

    @Override
    public String toString() {
        return backing.toString();
    }

    @Override
    public Consumer<E> getOnAdd() {
        return addDispatcher;
    }

    @Override
    public Consumer<E> getOnRemove() {
        return removeDispatcher;
    }

    @Override
    public OccSubscription subscribeOnAdd(Consumer<? super E> listener) {
        addListeners.add(listener);
        return new DefaultOccSubscription(() -> addListeners.remove(listener));
    }

    @Override
    public OccSubscription subscribeOnRemove(Consumer<? super E> listener) {
        removeListeners.add(listener);
        return new DefaultOccSubscription(() -> removeListeners.remove(listener));
    }

    private final class ObservableSetIterator implements Iterator<E> {

        private final Iterator<E> backing;
        private E last;

        ObservableSetIterator(Iterator<E> backing) {
            this.backing = backing;
        }

        @Override
        public boolean hasNext() {
            return backing.hasNext();
        }

        @Override
        public E next() {
            last = backing.next();
            return last;
        }

        @Override
        public void remove() {
            E removed = last;
            backing.remove();
            removeDispatcher.accept(removed);
        }

    }

}
