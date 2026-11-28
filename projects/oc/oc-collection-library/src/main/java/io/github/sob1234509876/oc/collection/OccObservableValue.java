package io.github.sob1234509876.oc.collection;

import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.Consumer;

public interface OccObservableValue<V> {

    @NonNull
    Optional<@Nullable V> get();

    void set(@Nullable V v);

    @NonNull
    Consumer<@Nullable V> getOnSet();

    /**
     * Registers {@code listener} for set events and returns a handle that unregisters it: after
     * the handle is closed the listener receives no further set events. The payload carries the
     * new value only; listeners on the same event fire in registration order.
     */
    @NonNull
    OccSubscription subscribeOnSet(@NonNull Consumer<? super V> listener);

}
