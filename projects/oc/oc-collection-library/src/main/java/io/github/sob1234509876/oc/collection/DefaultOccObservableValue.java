package io.github.sob1234509876.oc.collection;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Decorator-free scalar implementation of {@link OccObservableValue}: the value is held directly,
 * the single set event is dispatched to a snapshot of the listener registry so a listener can
 * close its own subscription or re-enter {@code set} safely.
 */
class DefaultOccObservableValue<V> implements OccObservableValue<V> {

    private final List<Consumer<? super V>> setListeners = new ArrayList<>();
    private final Consumer<V> setDispatcher = value -> {
        // Dispatch over a snapshot: listeners added or removed during the dispatch affect only
        // later events, never the one in flight.
        for (Consumer<? super V> listener : new ArrayList<>(setListeners)) {
            listener.accept(value);
        }
    };
    private V value;

    DefaultOccObservableValue(V initialValue) {
        this.value = initialValue;
    }

    @Override
    public Optional<V> get() {
        return Optional.ofNullable(value);
    }

    @Override
    public void set(V v) {
        // Only a real change fires: assigning an equal value (or the same reference) stays silent,
        // which is what lets derived state react without diffing itself.
        if (Objects.equals(value, v)) {
            return;
        }
        value = v;
        setDispatcher.accept(v);
    }

    @Override
    public Consumer<V> getOnSet() {
        // The dispatcher is a stable instance: every caller holds the same consumer forever, so
        // wrapping code can treat getOnSet() as an identity-stable event source.
        return setDispatcher;
    }

    @Override
    public OccSubscription subscribeOnSet(Consumer<? super V> listener) {
        setListeners.add(listener);
        return new DefaultOccSubscription(() -> setListeners.remove(listener));
    }

}
