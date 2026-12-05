package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiAction;
import lombok.Getter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;

/**
 * Implementation of {@link OcEngineApiAction}: one skill an entity or building type exposes to
 * clients. It is a type ancestor (name, description, creation time) plus the engine side effect as
 * a {@link Runnable}: a future client "call action" command will trigger {@link #run()}. This
 * milestone ships the type and the mounting on entity and building types only — no engine command
 * decodes client calls yet.
 */
@SuppressWarnings("ClassCanBeRecord")
@Getter
@RequiredArgsConstructor
public class OcEngineAction implements OcEngineApiAction {

    @NonNull
    private final String name;

    @NonNull
    private final String description;

    private final long creationTime;

    /** The action's effect; {@code null} keeps {@link #run()} a no-op until content wires logic. */
    @Nullable
    private final Runnable logic;

    @Override
    public void run() {
        if (logic != null) {
            logic.run();
        }
    }
}
