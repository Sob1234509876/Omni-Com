package io.github.sob1234509876.oc.engine.api.instruction;

import lombok.NonNull;
import org.jetbrains.annotations.NotNull;

/**
 * Lifecycle strategy of a standing instruction, driving how the engine evaluates it
 * each tick. Both modes loop over {@link OcEngineApiInstruction#getLoops()} rounds,
 * throttled by {@link OcEngineApiInstruction#getIntervalTicks()}.
 */
public enum OcEngineApiInstructionMode {

    /**
     * Move up to {@code amount} items from source to target, one full transfer per
     * round; when a transfer completes the round counts. With {@code loops == 0} the
     * instruction repeats forever, otherwise it unregisters itself once the loop count
     * is reached, so the entry disappears from the registry by itself.
     */
    TRANSFER,

    /**
     * Keep the target inventory stocked at {@code amount}: whenever the target stock
     * falls below that level, the engine automatically issues replenishing transfers
     * from the source. A round is counted once a replenishment arrived (the watermark
     * holds again); {@code loops == 0} keeps the instruction registered until it is
     * cancelled by name, a reached loop count unregisters it.
     */
    KEEP_STOCKED;

    // Wire spelling: kebab case ("keep-stocked"), per the owner's naming rule for string
    // identifiers. fromJson tolerates the legacy ALL_CAPS spelling so documents persisted
    // before the rename still restore.
    @NonNull
    public String json() {
        return name().toLowerCase().replace('_', '-');
    }

    public static @NonNull OcEngineApiInstructionMode fromJson(@NonNull String text) {
        return valueOf(text.trim().toUpperCase().replace('-', '_'));
    }

}
