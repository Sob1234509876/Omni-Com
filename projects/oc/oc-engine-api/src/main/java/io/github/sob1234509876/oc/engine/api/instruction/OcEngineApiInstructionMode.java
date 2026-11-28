package io.github.sob1234509876.oc.engine.api.instruction;

/**
 * Lifecycle strategy of a standing instruction, driving how the engine evaluates it
 * each tick.
 */
public enum OcEngineApiInstructionMode {

    /**
     * Move up to {@code amount} items from source to target once; once the transfer
     * completes the engine unregisters the instruction, so the entry disappears from
     * the registry by itself.
     */
    TRANSFER,

    /**
     * Keep the target inventory stocked at {@code amount}: whenever the target stock
     * falls below that level, the engine automatically issues replenishing transfers
     * from the source. The instruction stays registered until it is cancelled by name.
     */
    KEEP_STOCKED

}
