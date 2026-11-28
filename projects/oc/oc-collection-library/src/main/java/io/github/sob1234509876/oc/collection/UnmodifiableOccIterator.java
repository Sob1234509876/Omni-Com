package io.github.sob1234509876.oc.collection;

import java.util.Iterator;

/**
 * Read-only iterator wrapper shared by the unmodifiable views: traversal passes through, the
 * remove path is rejected so no mutation can sneak in through the element view.
 */
class UnmodifiableOccIterator<E> implements Iterator<E> {

    private final Iterator<E> delegate;

    UnmodifiableOccIterator(Iterator<E> delegate) {
        this.delegate = delegate;
    }

    @Override
    public boolean hasNext() {
        return delegate.hasNext();
    }

    @Override
    public E next() {
        return delegate.next();
    }

    @Override
    public void remove() {
        throw new UnsupportedOperationException("unmodifiable iterator");
    }

}
