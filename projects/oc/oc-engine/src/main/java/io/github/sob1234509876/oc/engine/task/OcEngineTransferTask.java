package io.github.sob1234509876.oc.engine.task;

import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NonNull;
import lombok.ToString;

/**
 * Move the stack's amount of its item from {@code source} to {@code target}. The logistic system
 * executes it in the logistic phase, transferring up to what the source holds and the target can
 * still store, then marks the task done — which is what the instruction system watches for its
 * in-flight accounting.
 */
@Getter
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class OcEngineTransferTask extends OcEngineAbstractTask {

    @NonNull
    private final OcEngineInventoryInstance source;

    @NonNull
    private final OcEngineInventoryInstance target;

    @NonNull
    private final OcEngineItemStack stack;

    /** Set by the logistic system when the transfer attempt ran; watched by the instruction system. */
    @EqualsAndHashCode.Exclude
    @Getter(lombok.AccessLevel.NONE)
    private boolean done;

    public OcEngineTransferTask(@NonNull String issuer, long creationTick,
            @NonNull OcEngineInventoryInstance source, @NonNull OcEngineInventoryInstance target,
            @NonNull OcEngineItemStack stack) {
        super(issuer, creationTick);
        this.source = source;
        this.target = target;
        this.stack = stack;
    }

    public boolean isDone() {
        return done;
    }

    public void setDone(boolean done) {
        this.done = done;
    }
}
