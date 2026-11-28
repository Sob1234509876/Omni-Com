package io.github.sob1234509876.oc.collection;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * Decorator over any backing {@link List}: every mutation path that actually changes the list
 * fires an add, set or remove event, including the leak paths plain wrappers miss
 * ({@code Iterator.remove}, {@code ListIterator.set/add}, {@code subList}, bulk removals,
 * {@code clear}). Event payloads carry list indices, so all of them are dispatched by the root
 * list and use absolute parent indices for {@code subList} mutations.
 *
 * <p>Each event has its own listener registry plus one stable dispatcher instance, so
 * {@code getOnAdd()}/{@code getOnSet()}/{@code getOnRemove()} always return the same consumers
 * while {@code subscribeOnXxx} operates the registries.
 */
@RequiredArgsConstructor
class DefaultOccObservableList<E> implements OccObservableList<E> {

    @NonNull
    private final List<E> backing;

    private final List<BiConsumer<? super Integer, ? super E>> addListeners = new ArrayList<>();
    private final List<BiConsumer<? super Integer, ? super E>> setListeners = new ArrayList<>();
    private final List<Consumer<? super Integer>> removeListeners = new ArrayList<>();

    private final BiConsumer<Integer, E> addDispatcher = (index, element) -> {
        // Snapshot before dispatch: re-entrant mutation from inside a listener is safe and
        // deterministic (nested events fire immediately, depth first).
        for (BiConsumer<? super Integer, ? super E> listener : new ArrayList<>(addListeners)) {
            listener.accept(index, element);
        }
    };
    private final BiConsumer<Integer, E> setDispatcher = (index, element) -> {
        for (BiConsumer<? super Integer, ? super E> listener : new ArrayList<>(setListeners)) {
            listener.accept(index, element);
        }
    };
    private final Consumer<Integer> removeDispatcher = index -> {
        for (Consumer<? super Integer> listener : new ArrayList<>(removeListeners)) {
            listener.accept(index);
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
        return listIterator();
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
        if (added) {
            addDispatcher.accept(backing.size() - 1, element);
        }
        return added;
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean remove(Object o) {
        // The remove event carries the index, so the victim is located first; per the List
        // contract remove(Object) removes the first equal element, which indexOf finds.
        int index = backing.indexOf(o);
        if (index < 0) {
            return false;
        }
        backing.remove(index);
        removeDispatcher.accept(index);
        return true;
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
    public boolean addAll(int index, Collection<? extends E> c) {
        boolean changed = false;
        for (E element : c) {
            add(index, element);
            index++;
            changed = true;
        }
        return changed;
    }

    @Override
    public boolean removeAll(Collection<?> c) {
        return removeIf(c::contains);
    }

    @Override
    public boolean retainAll(Collection<?> c) {
        return removeIf(element -> !c.contains(element));
    }

    @Override
    public boolean removeIf(Predicate<? super E> filter) {
        // After a ListIterator removal the cursor is reset onto the removed position, so
        // nextIndex() is exactly the index the removed element occupied at that moment.
        boolean changed = false;
        ListIterator<E> iterator = backing.listIterator();
        while (iterator.hasNext()) {
            E element = iterator.next();
            if (filter.test(element)) {
                iterator.remove();
                removeDispatcher.accept(iterator.nextIndex());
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
        // Snapshot first, then clear, then announce: every removed element is reported with its
        // original index, in ascending encounter order.
        int removedCount = backing.size();
        backing.clear();
        for (int i = 0; i < removedCount; i++) {
            removeDispatcher.accept(i);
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
    public E get(int index) {
        return backing.get(index);
    }

    @Override
    public E set(int index, E element) {
        E old = backing.set(index, element);
        // Only a real change fires: writing an equal element stays silent.
        if (!Objects.equals(old, element)) {
            setDispatcher.accept(index, element);
        }
        return old;
    }

    @Override
    public void add(int index, E element) {
        backing.add(index, element);
        addDispatcher.accept(index, element);
    }

    @Override
    public E remove(int index) {
        E removed = backing.remove(index);
        removeDispatcher.accept(index);
        return removed;
    }

    @Override
    public int indexOf(Object o) {
        return backing.indexOf(o);
    }

    @Override
    public int lastIndexOf(Object o) {
        return backing.lastIndexOf(o);
    }

    @Override
    public ListIterator<E> listIterator() {
        return listIterator(0);
    }

    @Override
    public ListIterator<E> listIterator(int index) {
        return new ObservableListIterator(backing.listIterator(index));
    }

    @Override
    public List<E> subList(int fromIndex, int toIndex) {
        Objects.checkFromToIndex(fromIndex, toIndex, size());
        return new ObservableSubList(fromIndex, toIndex);
    }

    @Override
    public void replaceAll(UnaryOperator<E> operator) {
        // Computed against a snapshot and applied through set(), so every actually changed
        // position fires exactly one set event with its final element.
        List<E> mapped = new ArrayList<>(backing);
        mapped.replaceAll(operator);
        for (int i = 0; i < mapped.size(); i++) {
            set(i, mapped.get(i));
        }
    }

    @Override
    public void sort(Comparator<? super E> comparator) {
        List<E> sorted = new ArrayList<>(backing);
        sorted.sort(comparator);
        for (int i = 0; i < sorted.size(); i++) {
            set(i, sorted.get(i));
        }
    }

    @Override
    public BiConsumer<Integer, E> getOnAdd() {
        return addDispatcher;
    }

    @Override
    public BiConsumer<Integer, E> getOnSet() {
        return setDispatcher;
    }

    @Override
    public Consumer<Integer> getOnRemove() {
        return removeDispatcher;
    }

    @Override
    public OccSubscription subscribeOnAdd(BiConsumer<? super Integer, ? super E> listener) {
        addListeners.add(listener);
        return new DefaultOccSubscription(() -> addListeners.remove(listener));
    }

    @Override
    public OccSubscription subscribeOnSet(BiConsumer<? super Integer, ? super E> listener) {
        setListeners.add(listener);
        return new DefaultOccSubscription(() -> setListeners.remove(listener));
    }

    @Override
    public OccSubscription subscribeOnRemove(Consumer<? super Integer> listener) {
        removeListeners.add(listener);
        return new DefaultOccSubscription(() -> removeListeners.remove(listener));
    }

    private final class ObservableListIterator implements ListIterator<E> {

        private final ListIterator<E> backing;
        private int index = -1;
        private E last;

        ObservableListIterator(ListIterator<E> backing) {
            this.backing = backing;
        }

        @Override
        public boolean hasNext() {
            return backing.hasNext();
        }

        @Override
        public E next() {
            E next = backing.next();
            // The element just returned sits at previousIndex() after a next() step.
            index = backing.previousIndex();
            last = next;
            return next;
        }

        @Override
        public boolean hasPrevious() {
            return backing.hasPrevious();
        }

        @Override
        public E previous() {
            E previous = backing.previous();
            // The element just returned sits at nextIndex() after a previous() step.
            index = backing.nextIndex();
            last = previous;
            return previous;
        }

        @Override
        public int nextIndex() {
            return backing.nextIndex();
        }

        @Override
        public int previousIndex() {
            return backing.previousIndex();
        }

        @Override
        public void remove() {
            backing.remove();
            // After the removal the cursor is reset onto the removed position, so nextIndex()
            // is the index the removed element occupied at that moment (both step directions).
            removeDispatcher.accept(backing.nextIndex());
        }

        @Override
        public void set(E element) {
            backing.set(element);
            if (!Objects.equals(last, element)) {
                setDispatcher.accept(index, element);
            }
        }

        @Override
        public void add(E element) {
            // A ListIterator insert lands on the cursor position and then shifts the cursor;
            // the position before the insert is the index the element occupies afterwards.
            int inserted = backing.nextIndex();
            backing.add(element);
            index = -1;
            addDispatcher.accept(inserted, element);
        }

    }

    private final class ObservableSubList implements List<E> {

        private int offset;
        private int size;

        ObservableSubList(int fromIndex, int toIndex) {
            offset = fromIndex;
            size = toIndex - fromIndex;
        }

        @Override
        public int size() {
            return size;
        }

        @Override
        public boolean isEmpty() {
            return size == 0;
        }

        @Override
        public boolean contains(Object o) {
            return indexOf(o) >= 0;
        }

        @Override
        public Iterator<E> iterator() {
            return listIterator();
        }

        @Override
        public Object[] toArray() {
            Object[] array = new Object[size];
            for (int i = 0; i < size; i++) {
                array[i] = get(i);
            }
            return array;
        }

        @Override
        public <T> T[] toArray(T[] a) {
            return snapshot().toArray(a);
        }

        @Override
        public boolean add(E element) {
            add(size, element);
            return true;
        }

        @Override
        public boolean remove(Object o) {
            int index = indexOf(o);
            if (index < 0) {
                return false;
            }
            remove(index);
            return true;
        }

        @Override
        public boolean containsAll(Collection<?> c) {
            for (Object o : c) {
                if (!contains(o)) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public boolean addAll(Collection<? extends E> c) {
            return addAll(size, c);
        }

        @Override
        public boolean addAll(int index, Collection<? extends E> c) {
            Objects.checkIndex(index, size + 1);
            boolean changed = false;
            for (E element : c) {
                add(index, element);
                index++;
                changed = true;
            }
            return changed;
        }

        @Override
        public boolean removeAll(Collection<?> c) {
            return removeIf(c::contains);
        }

        @Override
        public boolean retainAll(Collection<?> c) {
            return removeIf(element -> !c.contains(element));
        }

        @Override
        public boolean removeIf(Predicate<? super E> filter) {
            // Removals go through the sublist iterator, which is rooted in the parent's
            // observable iterator: every removal is announced by the parent with an absolute index.
            boolean changed = false;
            ListIterator<E> iterator = listIterator();
            while (iterator.hasNext()) {
                if (filter.test(iterator.next())) {
                    iterator.remove();
                    changed = true;
                }
            }
            return changed;
        }

        @Override
        public void clear() {
            ListIterator<E> iterator = listIterator();
            while (iterator.hasNext()) {
                iterator.next();
                iterator.remove();
            }
        }

        @Override
        public boolean equals(Object obj) {
            return snapshot().equals(obj);
        }

        @Override
        public int hashCode() {
            return snapshot().hashCode();
        }

        @Override
        public String toString() {
            return snapshot().toString();
        }

        @Override
        public E get(int index) {
            Objects.checkIndex(index, size);
            return DefaultOccObservableList.this.get(offset + index);
        }

        @Override
        public E set(int index, E element) {
            Objects.checkIndex(index, size);
            // Routed through the parent, so the set event fires with the absolute index.
            return DefaultOccObservableList.this.set(offset + index, element);
        }

        @Override
        public void add(int index, E element) {
            Objects.checkIndex(index, size + 1);
            // Routed through the parent, so the add event fires with the absolute index.
            DefaultOccObservableList.this.add(offset + index, element);
            size++;
        }

        @Override
        public E remove(int index) {
            Objects.checkIndex(index, size);
            // Routed through the parent, so the remove event fires with the absolute index.
            E removed = DefaultOccObservableList.this.remove(offset + index);
            size--;
            return removed;
        }

        @Override
        public int indexOf(Object o) {
            for (int i = 0; i < size; i++) {
                if (Objects.equals(get(i), o)) {
                    return i;
                }
            }
            return -1;
        }

        @Override
        public int lastIndexOf(Object o) {
            for (int i = size - 1; i >= 0; i--) {
                if (Objects.equals(get(i), o)) {
                    return i;
                }
            }
            return -1;
        }

        @Override
        public ListIterator<E> listIterator() {
            return listIterator(0);
        }

        @Override
        public ListIterator<E> listIterator(int index) {
            Objects.checkIndex(index, size + 1);
            return new ObservableSubListIterator(index);
        }

        @Override
        public List<E> subList(int fromIndex, int toIndex) {
            Objects.checkFromToIndex(fromIndex, toIndex, size);
            // Nested sublists are still rooted at the parent, so event indices stay absolute.
            return new ObservableSubList(offset + fromIndex, offset + toIndex);
        }

        @Override
        public void replaceAll(UnaryOperator<E> operator) {
            List<E> mapped = snapshot();
            mapped.replaceAll(operator);
            for (int i = 0; i < mapped.size(); i++) {
                set(i, mapped.get(i));
            }
        }

        @Override
        public void sort(Comparator<? super E> comparator) {
            List<E> sorted = snapshot();
            sorted.sort(comparator);
            for (int i = 0; i < sorted.size(); i++) {
                set(i, sorted.get(i));
            }
        }

        private List<E> snapshot() {
            List<E> copy = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                copy.add(get(i));
            }
            return copy;
        }

        private final class ObservableSubListIterator implements ListIterator<E> {

            private final ListIterator<E> backing;

            ObservableSubListIterator(int index) {
                // Rooted in the parent's observable iterator, so remove/set/add announce
                // themselves with absolute parent indices without extra bookkeeping here.
                backing = DefaultOccObservableList.this.listIterator(offset + index);
            }

            @Override
            public boolean hasNext() {
                return backing.nextIndex() < offset + size;
            }

            @Override
            public E next() {
                if (backing.nextIndex() >= offset + size) {
                    throw new NoSuchElementException();
                }
                return backing.next();
            }

            @Override
            public boolean hasPrevious() {
                return backing.previousIndex() >= offset;
            }

            @Override
            public E previous() {
                if (backing.previousIndex() < offset) {
                    throw new NoSuchElementException();
                }
                return backing.previous();
            }

            @Override
            public int nextIndex() {
                return backing.nextIndex() - offset;
            }

            @Override
            public int previousIndex() {
                return backing.previousIndex() - offset;
            }

            @Override
            public void remove() {
                backing.remove();
                size--;
            }

            @Override
            public void set(E element) {
                backing.set(element);
            }

            @Override
            public void add(E element) {
                backing.add(element);
                size++;
            }

        }

    }

}
