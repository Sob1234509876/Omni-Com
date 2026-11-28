package io.github.sob1234509876.oc.collection;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * Read-only view of an {@link OccObservableValue}: reads and subscribe registrations pass through
 * to the delegate (so the view always mirrors the source and its subscriptions receive source
 * events), {@code set} throws {@link UnsupportedOperationException}.
 */
class UnmodifiableOccObservableValue<V> implements OccObservableValue<V> {

    private final OccObservableValue<V> delegate;

    UnmodifiableOccObservableValue(OccObservableValue<V> delegate) {
        this.delegate = delegate;
    }

    @Override
    public Optional<V> get() {
        return delegate.get();
    }

    @Override
    public void set(V v) {
        throw new UnsupportedOperationException("unmodifiable observable value");
    }

    @Override
    public Consumer<V> getOnSet() {
        return delegate.getOnSet();
    }

    @Override
    public OccSubscription subscribeOnSet(Consumer<? super V> listener) {
        return delegate.subscribeOnSet(listener);
    }

}
