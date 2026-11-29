package io.github.sob1234509876.oc.collection;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Queue;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Decorator over any backing {@link Queue}: the two insertion shapes fire their own events
 * ({@code add} fires the add event, {@code offer} fires the offer event, neither fires the
 * other's) and every successful removal fires the payload-less poll event — including
 * {@code remove(Object)}, {@code iterator().remove()}, bulk removals and {@code clear}.
 * {@code peek}/{@code element} are read-only and never fire.
 *
 * <p>Each event has its own listener registry plus one stable dispatcher instance, so
 * {@code getOnAdd()}/{@code getOnOffer()}/{@code getOnPoll()} always return the same consumers
 * while {@code subscribeOnXxx} operates the registries.
 */
@SuppressWarnings("EqualsDoesntCheckParameterClass")
@RequiredArgsConstructor
class DefaultOccObservableQueue<E> implements OccObservableQueue<E> {

    @NonNull
    private final Queue<E> backing;

    private final List<Consumer<? super E>> addListeners = new ArrayList<>();
    private final List<Consumer<? super E>> offerListeners = new ArrayList<>();
    private final List<Runnable> pollListeners = new ArrayList<>();

    private final Consumer<E> addDispatcher = element -> {
        // Snapshot before dispatch: re-entrant mutation from inside a listener is safe and
        // deterministic (nested events fire immediately, depth first).
        for (Consumer<? super E> listener : new ArrayList<>(addListeners)) {
            listener.accept(element);
        }
    };
    private final Consumer<E> offerDispatcher = element -> {
        for (Consumer<? super E> listener : new ArrayList<>(offerListeners)) {
            listener.accept(element);
        }
    };
    private final Runnable pollDispatcher = () -> {
        for (Runnable listener : new ArrayList<>(pollListeners)) {
            listener.run();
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
        return new ObservableQueueIterator(backing.iterator());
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
        // A failing add (capacity-restricted backing) throws before any state changes, so it
        // never fires; a successful add fires only the add event, never the offer event.
        backing.add(element);
        addDispatcher.accept(element);
        return true;
    }

    @Override
    public boolean offer(E element) {
        boolean offered = backing.offer(element);
        // A refused offer changes nothing, so it stays silent; a successful offer fires only
        // the offer event, never the add event.
        if (offered) {
            offerDispatcher.accept(element);
        }
        return offered;
    }

    @Override
    public boolean remove(Object o) {
        boolean removed = backing.remove(o);
        if (removed) {
            pollDispatcher.run();
        }
        return removed;
    }

    @Override
    public boolean containsAll(Collection<?> c) {
        return backing.containsAll(c);
    }

    @Override
    public boolean addAll(Collection<? extends E> c) {
        // Bulk insertion is a repeated add(), so it fires the add event per element.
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
        // poll events match the removal order.
        boolean changed = false;
        Iterator<E> iterator = backing.iterator();
        while (iterator.hasNext()) {
            E element = iterator.next();
            if (filter.test(element)) {
                iterator.remove();
                pollDispatcher.run();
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
        int removedCount = backing.size();
        backing.clear();
        // clear() is a bulk removal: one poll event per removed element, nothing else.
        for (int i = 0; i < removedCount; i++) {
            pollDispatcher.run();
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
    public E remove() {
        // Queue.remove() throws on an empty queue before any state changes, so it never fires.
        E head = backing.remove();
        pollDispatcher.run();
        return head;
    }

    @Override
    public E poll() {
        // The emptiness check happens before the poll: a null return then unambiguously means
        // "the queue was empty", which also keeps poll() honest for backings that allow null
        // elements (where a null result could otherwise be a real removed head).
        boolean wasEmpty = backing.isEmpty();
        E head = backing.poll();
        if (!wasEmpty) {
            pollDispatcher.run();
        }
        return head;
    }

    @Override
    public E peek() {
        return backing.peek();
    }

    @Override
    public E element() {
        return backing.element();
    }

    @Override
    public Consumer<E> getOnAdd() {
        return addDispatcher;
    }

    @Override
    public Consumer<E> getOnOffer() {
        return offerDispatcher;
    }

    @Override
    public Runnable getOnPoll() {
        return pollDispatcher;
    }

    @Override
    public OccSubscription subscribeOnAdd(Consumer<? super E> listener) {
        addListeners.add(listener);
        return new DefaultOccSubscription(() -> addListeners.remove(listener));
    }

    @Override
    public OccSubscription subscribeOnOffer(Consumer<? super E> listener) {
        offerListeners.add(listener);
        return new DefaultOccSubscription(() -> offerListeners.remove(listener));
    }

    @Override
    public OccSubscription subscribeOnPoll(Runnable listener) {
        pollListeners.add(listener);
        return new DefaultOccSubscription(() -> pollListeners.remove(listener));
    }

    private final class ObservableQueueIterator implements Iterator<E> {

        private final Iterator<E> backing;

        ObservableQueueIterator(Iterator<E> backing) {
            this.backing = backing;
        }

        @Override
        public boolean hasNext() {
            return backing.hasNext();
        }

        @Override
        public E next() {
            return backing.next();
        }

        @Override
        public void remove() {
            // Iterator removal is a removal like any other: it follows the poll semantics.
            backing.remove();
            pollDispatcher.run();
        }

    }

}
