package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngine;
import lombok.Getter;
import lombok.NonNull;

import java.util.LinkedHashMap;
import java.util.Map;

// The creation context the type definitions share while the factory assembles one content
// graph: it carries the engine (for the built-in registry lookups the enriching definitions
// need) and the recycle action's logic, and it stores every created type under its defining
// class so a later definition can reference an earlier one during the create phase. The
// factory puts the finished types into the engine registries afterwards in its own order, so
// the registry insertion order stays independent of the creation order.
public final class OcTestTypeContext {

    @Getter
    @NonNull
    private final OcEngine engine;

    // The recycle action's effect; the plugin passes its own counter increment so a test can
    // observe the ACTION order completion through the plugin instance.
    @Getter
    @NonNull
    private final Runnable recycleLogic;

    @NonNull
    private final Map<Class<?>, Object> created = new LinkedHashMap<>();

    public OcTestTypeContext(@NonNull OcEngine engine, @NonNull Runnable recycleLogic) {
        this.engine = engine;
        this.recycleLogic = recycleLogic;
    }

    // Files the freshly created type under its defining class for the later definitions.
    public <T> T put(@NonNull Class<?> definition, @NonNull T type) {
        created.put(definition, type);
        return type;
    }

    // The dependency a definition references, read back under its engine type (the defining
    // class only keys the store, the value is the engine's type object). Every dependency is
    // created before its dependent, so a miss here is a wiring bug, not a lookup miss.
    public <T> T get(@NonNull Class<?> definition, @NonNull Class<T> type) {
        var value = type.cast(created.get(definition));
        if (value == null) {
            throw new IllegalStateException("test type not created yet: "
                    + definition.getSimpleName());
        }
        return value;
    }
}
