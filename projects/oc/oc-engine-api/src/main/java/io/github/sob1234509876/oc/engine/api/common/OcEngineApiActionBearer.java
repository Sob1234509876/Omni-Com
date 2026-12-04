package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiAction;
import lombok.NonNull;

/**
 * Shared mixin for every type that mounts actions (skills clients can call on its
 * instances) — shared by {@code OcEngineApiEntity} and {@code OcEngineApiBuilding}.
 */
public interface OcEngineApiActionBearer {

    /**
     * The actions mounted on the type; empty until content mounts actions. The list is
     * observable: mount and unmount are visible to subscribers.
     */
    @NonNull
    OccObservableList<@NonNull OcEngineApiAction> getActions();

}
