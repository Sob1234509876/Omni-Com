package io.github.sob1234509876.oc.collection;

import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.function.Consumer;

public interface OccObservableSet<E> extends Set<E> {

    @NonNull
    Consumer<@Nullable E> getOnAdd();

    @NonNull
    Consumer<@Nullable E> getOnRemove();

    /**
     * Registers {@code listener} for add events and returns a handle that unregisters it: after
     * the handle is closed the listener receives no further add events. An add event only fires
     * when the element was actually added (not already present); listeners on the same event fire
     * in registration order.
     */
    @NonNull
    OccSubscription subscribeOnAdd(@NonNull Consumer<? super E> listener);

    /**
     * Registers {@code listener} for remove events and returns a handle that unregisters it: after
     * the handle is closed the listener receives no further remove events. A remove event only
     * fires when the element was actually removed; listeners on the same event fire in
     * registration order.
     */
    @NonNull
    OccSubscription subscribeOnRemove(@NonNull Consumer<? super E> listener);

}
