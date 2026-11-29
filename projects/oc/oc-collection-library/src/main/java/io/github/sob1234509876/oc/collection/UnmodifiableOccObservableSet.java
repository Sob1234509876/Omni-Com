package io.github.sob1234509876.oc.collection;

import java.util.Collection;
import java.util.Iterator;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Read-only view of an {@link OccObservableSet}: reads and subscribe registrations pass through
 * to the delegate (so the view always mirrors the source and its subscriptions receive source
 * events), every mutation throws {@link UnsupportedOperationException}.
 */
@SuppressWarnings("EqualsDoesntCheckParameterClass")
class UnmodifiableOccObservableSet<E> implements OccObservableSet<E> {

    private final OccObservableSet<E> delegate;

    UnmodifiableOccObservableSet(OccObservableSet<E> delegate) {
        this.delegate = delegate;
    }

    @Override
    public int size() {
        return delegate.size();
    }

    @Override
    public boolean isEmpty() {
        return delegate.isEmpty();
    }

    @Override
    public boolean contains(Object o) {
        return delegate.contains(o);
    }

    @Override
    public Iterator<E> iterator() {
        return new UnmodifiableOccIterator<>(delegate.iterator());
    }

    @Override
    public Object[] toArray() {
        return delegate.toArray();
    }

    @Override
    public <T> T[] toArray(T[] a) {
        return delegate.toArray(a);
    }

    @Override
    public boolean add(E e) {
        throw new UnsupportedOperationException("unmodifiable observable set");
    }

    @Override
    public boolean remove(Object o) {
        throw new UnsupportedOperationException("unmodifiable observable set");
    }

    @Override
    public boolean containsAll(Collection<?> c) {
        return delegate.containsAll(c);
    }

    @Override
    public boolean addAll(Collection<? extends E> c) {
        throw new UnsupportedOperationException("unmodifiable observable set");
    }

    @Override
    public boolean retainAll(Collection<?> c) {
        throw new UnsupportedOperationException("unmodifiable observable set");
    }

    @Override
    public boolean removeAll(Collection<?> c) {
        throw new UnsupportedOperationException("unmodifiable observable set");
    }

    @Override
    public boolean removeIf(Predicate<? super E> filter) {
        throw new UnsupportedOperationException("unmodifiable observable set");
    }

    @Override
    public void clear() {
        throw new UnsupportedOperationException("unmodifiable observable set");
    }

    @Override
    public boolean equals(Object obj) {
        return delegate.equals(obj);
    }

    @Override
    public int hashCode() {
        return delegate.hashCode();
    }

    @Override
    public String toString() {
        return delegate.toString();
    }

    @Override
    public Consumer<E> getOnAdd() {
        return delegate.getOnAdd();
    }

    @Override
    public Consumer<E> getOnRemove() {
        return delegate.getOnRemove();
    }

    @Override
    public OccSubscription subscribeOnAdd(Consumer<? super E> listener) {
        return delegate.subscribeOnAdd(listener);
    }

    @Override
    public OccSubscription subscribeOnRemove(Consumer<? super E> listener) {
        return delegate.subscribeOnRemove(listener);
    }

}
