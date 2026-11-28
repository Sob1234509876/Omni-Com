package io.github.sob1234509876.oc.collection;

import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.function.BiConsumer;

public interface OccObservableMap<K,V> extends Map<K,V> {

    @NonNull
    BiConsumer<@Nullable K,V> getOnPut();

    @NonNull
    BiConsumer<@Nullable K,V> getOnRemove();

    /**
     * Registers {@code listener} for put events and returns a handle that unregisters it: after
     * the handle is closed the listener receives no further put events. A put event fires for a
     * brand new key and for an existing key whose value actually changed, in both cases carrying
     * the key and the new value; listeners on the same event fire in registration order.
     */
    @NonNull
    OccSubscription subscribeOnPut(@NonNull BiConsumer<? super K, ? super V> listener);

    /**
     * Registers {@code listener} for remove events and returns a handle that unregisters it: after
     * the handle is closed the listener receives no further remove events. The payload carries the
     * removed key and the value it mapped to; listeners on the same event fire in registration
     * order.
     */
    @NonNull
    OccSubscription subscribeOnRemove(@NonNull BiConsumer<? super K, ? super V> listener);

}
