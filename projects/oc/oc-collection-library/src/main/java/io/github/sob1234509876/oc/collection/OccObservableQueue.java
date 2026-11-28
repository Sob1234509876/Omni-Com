package io.github.sob1234509876.oc.collection;

import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.Queue;
import java.util.function.Consumer;

public interface OccObservableQueue<E> extends Queue<E> {

    @NonNull
    Consumer<@Nullable E> getOnAdd();

    @NonNull
    Consumer<@NonNull E> getOnOffer();

    @NonNull
    Runnable getOnPoll();

    /**
     * Registers {@code listener} for add events and returns a handle that unregisters it: after
     * the handle is closed the listener receives no further add events. An add event fires when
     * {@code add} succeeds (never when {@code offer} succeeds); listeners on the same event fire
     * in registration order.
     */
    @NonNull
    OccSubscription subscribeOnAdd(@NonNull Consumer<? super E> listener);

    /**
     * Registers {@code listener} for offer events and returns a handle that unregisters it: after
     * the handle is closed the listener receives no further offer events. An offer event fires
     * when {@code offer} succeeds (never when {@code add} succeeds); listeners on the same event
     * fire in registration order.
     */
    @NonNull
    OccSubscription subscribeOnOffer(@NonNull Consumer<? super E> listener);

    /**
     * Registers {@code listener} for poll events and returns a handle that unregisters it: after
     * the handle is closed the listener receives no further poll events. A poll event fires for
     * every successful removal ({@code poll}, {@code remove}, {@code remove(Object)},
     * {@code iterator().remove()}, bulk removals, {@code clear}); listeners on the same event fire
     * in registration order.
     */
    @NonNull
    OccSubscription subscribeOnPoll(@NonNull Runnable listener);

}
