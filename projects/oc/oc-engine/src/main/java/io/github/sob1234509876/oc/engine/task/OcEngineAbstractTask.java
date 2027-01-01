package io.github.sob1234509876.oc.engine.task;

import io.github.sob1234509876.oc.engine.api.task.OcEngineApiTask;
import lombok.Data;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

// Base class of every engine task: a data carrier that says what should happen, while the engine's
// task system routes it to the simulation system that decides how and when. Tasks are created by
// callers on any thread and handed to OcEngine#submit(OcEngineApiTask); the engine thread drains
// them at the start of a tick.
//
// Cancelling is a flag, not a callback: cancel() marks the task and the task system drops
// cancelled tasks before routing, so a cancelled order never reaches its system.
//
// The base run() deliberately fails: the engine routes the tasks it knows itself, so a bare base
// task reaching run() means a routing bug. External (unknown) tasks must be Runnables that
// override run() with their own logic — the task system falls back to running those directly on
// the engine thread.
@Data
@RequiredArgsConstructor
public abstract class OcEngineAbstractTask implements OcEngineApiTask {

    // Marker of who requested the task: the player id string for command-issued tasks, the task
    // name for engine-internal ones.
    @NonNull
    private final String issuer;

    // Engine tick the task was created at; informational, used by diagnostics and tests.
    private final long creationTick;

    // Set by cancel(); the task system silently drops the task at drain time.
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
