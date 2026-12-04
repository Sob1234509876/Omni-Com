package io.github.sob1234509876.oc.engine.api;

import io.github.sob1234509876.oc.collection.OccObservableMap;
import io.github.sob1234509876.oc.collection.OccObservableQueue;
import io.github.sob1234509876.oc.collection.OccObservableSet;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.instruction.OcEngineApiInstruction;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrderQueue;
import io.github.sob1234509876.oc.engine.api.task.OcEngineApiTask;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * The engine contract. Procedural operations are uniformly modelled as order queues on instances:
 * an entity carries one mixed {@link OcEngineApiOrderQueue} ({@link OcEngineApiOrder} over move,
 * attack move, attack, load, unload and action orders), a factory one over production and train
 * orders, a builder one over build orders. Queues execute one order at a time in offer order; the
 * executing order and its per tick progress are observable values on the queue
 * ({@code getCurrent()}/{@code getProgress()}).
 *
 * <p>Timeout semantics: an order's {@code timeoutTicks} budget counts from the tick the order
 * <em>became current</em> (queued waiting time never counts); {@code 0} disables the limit. An
 * order that exceeds its budget is silently dropped and the next pending order takes over.
 */
public interface OcEngineApiEngine extends OcEngineApiTypeAncestor {

    boolean isInit();

    void init() throws Exception;

    long getTick();

    void nextTick();

    @NonNull
    OccObservableQueue<@NonNull OcEngineApiTask> getTaskQueue();

    @NonNull
    OcEngineApiRegistries getRegistries();

    /**
     * Convenience accessor for the standing-instruction registry. The engine stores
     * this registry in {@link #getRegistries()} keyed by
     * {@link OcEngineApiInstruction} itself as the class key; the registry itself is
     * keyed by instruction name, which doubles as the cancellation handle. Entries
     * live until cancelled by name, or until they unregister themselves (a
     * {@code TRANSFER} instruction is removed once its transfer completes, while a
     * {@code KEEP_STOCKED} instruction keeps running until cancelled).
     *
     * @return the instruction registry
     * @throws IllegalStateException if no instruction registry has been registered yet
     */
    @NonNull
    default OcEngineApiRegistry<OcEngineApiInstruction> getInstructions() {
        return getRegistries().getByClass(OcEngineApiInstruction.class)
            // unchecked cast is safe: entries keyed by OcEngineApiInstruction.class are instruction registries by contract
            .map(registry -> registry)
            .orElseThrow(() -> new IllegalStateException("No instruction registry registered"));
    }

    @NonNull
    OccObservableSet<@NonNull OcEngineApiMap> getMaps();

    interface OcEngineApiRegistries extends OccObservableMap<@NonNull Class<@NonNull ?>, @NonNull OcEngineApiRegistry<@NonNull ?>> {
        @SuppressWarnings("unchecked")
        @NonNull
        default <C> Optional<@Nullable OcEngineApiRegistry<@NonNull C>> getByClass(@NonNull Class<@NonNull C> clazz) {
            var res = get(clazz);
            return Optional.ofNullable((@NonNull OcEngineApiRegistry<@NonNull C>) res);
        }
    }

}
