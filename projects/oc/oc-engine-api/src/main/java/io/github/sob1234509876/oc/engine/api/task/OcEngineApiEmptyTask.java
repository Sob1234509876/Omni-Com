package io.github.sob1234509876.oc.engine.api.task;

import lombok.NonNull;

public class OcEngineApiEmptyTask implements OcEngineApiTask {

    @NonNull
    public static final OcEngineApiEmptyTask INSTANCE = new OcEngineApiEmptyTask();

    @NonNull
    public static OcEngineApiEmptyTask getInstance() {
        return INSTANCE;
    }

    // Singleton only; use {@link #getInstance()} — no other instance must exist.
    private OcEngineApiEmptyTask() {
    }

    @Override
    public void run() {
    }

    @Override
    public void cancel() {
        // A no-op task has nothing to cancel; cancelling is always already done.
    }

    @Override
    public String toString() {
        return "";
    }
}
