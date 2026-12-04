package io.github.sob1234509876.oc.engine.task;

import io.github.sob1234509876.oc.engine.api.task.OcEngineApiTask;
import lombok.Data;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

/**
 * Base class of every engine task: a data carrier that says <em>what</em> should happen, while the
 * engine's task system routes it to the simulation system that decides <em>how</em> and
 * <em>when</em>. Tasks are created by callers on any thread and handed to
 * {@code OcEngine#submit(OcEngineApiTask)}; the engine thread drains them at the start of a tick.
 *
 * <p>Cancelling is a flag, not a callback: {@link #cancel()} marks the task and the task system
 * drops cancelled tasks before routing, so a cancelled order never reaches its system.
 *
 * <p>The base {@code run()} deliberately fails: the engine routes the tasks it knows itself, so a
 * bare base task reaching {@code run()} means a routing bug. External (unknown) tasks must be
 * {@link Runnable}s that override {@code run()} with their own logic — the task system falls back to
 * running those directly on the engine thread.
 */
@Data
@RequiredArgsConstructor
public abstract class OcEngineAbstractTask implements OcEngineApiTask {

    /** Marker of who requested the task; instruction-issued tasks carry the instruction name. */
    @NonNull
    private final String issuer;

    /** Engine tick the task was created at; informational, used by diagnostics and tests. */
    private final long creationTick;

    /** Set by {@link #cancel()}; the task system silently drops the task at drain time. */
    private boolean cancelled;

    @Override
    public void cancel() {
        this.cancelled = true;
    }

    @Override
    public void run() {
        throw new UnsupportedOperationException(
                "The engine routes tasks it knows itself; external tasks must override run().");
    }
}
