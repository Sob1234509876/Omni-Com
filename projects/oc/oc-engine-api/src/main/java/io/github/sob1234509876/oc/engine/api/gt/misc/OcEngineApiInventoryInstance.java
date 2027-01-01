package io.github.sob1234509876.oc.engine.api.gt.misc;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.collection.OccObservableValue;
import io.github.sob1234509876.oc.collection.OccSubscription;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasCapacity;
import lombok.NonNull;

public interface OcEngineApiInventoryInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiInventory>,
        OcEngineApiHasCapacity {

    @NonNull
    OccObservableList<@NonNull OcEngineApiItemStack> getItems();

    /**
     * The inventory's content version: a long counter (boxed as {@link Long} for the observable
     * value) incremented once for every real content change — a stack entering, leaving or being
     * replaced in {@link #getItems()}, or an existing stack's quantity changing. Subscribing to
     * this value is the inventory's content change stream; the listener runs after the change
     * (and after {@link #getUsedSpace()} has been brought in sync), so it can read the inventory
     * to decide what to do.
     */
    @NonNull
    OccObservableValue<@NonNull Long> getContentVersion();

    /**
     * Convenience listener over {@link #getContentVersion()}: runs once per real content change.
     * The returned handle unregisters the listener and is safe to close from inside the callback
     * (like every OccSubscription), which is what lets a self-cleaning listener remove itself.
     */
    @NonNull
    default OccSubscription subscribeOnContentChange(@NonNull Runnable listener) {
        return getContentVersion().subscribeOnSet(version -> listener.run());
    }

}
