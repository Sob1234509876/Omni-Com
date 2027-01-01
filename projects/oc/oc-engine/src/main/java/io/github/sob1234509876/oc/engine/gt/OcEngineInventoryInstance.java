package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.collection.OccObservableValue;
import io.github.sob1234509876.oc.collection.OccSubscription;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.gt.logistic.OcEngineApiPipeInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemStack;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

// Implementation of OcEngineApiInventoryInstance: the live half of the inventory pair. The engine
// keeps usedSpace in sync with the sum of the stack amounts; every mutation path goes through the
// inventory access helpers. The observable items list fires when a stack enters, leaves or is
// replaced, while each stack's observable amount fires when its quantity changes in place; the
// inventory listens to both, recomputes usedSpace before its content version bumps, and lets
// listeners follow the content change through getContentVersion()/subscribeOnContentChange().
// Pipes live on the inventory whose output side they feed: the pipe list is an observable
// collection here, not on the chunk (chunk-scoped storage is gone).
//
// The constructor takes only the identity fields without the type deep copy; prefer the factory
// in the root package.
@Data
public class OcEngineInventoryInstance
        implements OcEngineApiInventoryInstance {

    @NonNull
    private final String id;

    @NonNull
    private final OcEngineInventory type;

    @NonNull
    private final OccObservableList<@NonNull OcEngineApiItemStack> items = Occ.list();

    // Excluded from identity: every pipe holds its output inventory, so including the list in
    // equals/hashCode/toString would make inventory → pipes → pipe → output inventory recurse.
    @NonNull
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private final OccObservableList<@NonNull OcEngineApiPipeInstance> pipes = Occ.list();

    @NonNull
    private OcGggIntegerNumber usedSpace = OcEngineAmounts.ZERO;

    // Per-stack amount subscriptions, identity keyed: the same listener registration follows the
    // stack object while it sits in the items list and is closed when it leaves.
    @NonNull
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private final Map<@NonNull OcEngineApiItemStack, @NonNull OccSubscription> stackAmountSubscriptions =
            new IdentityHashMap<>();

    @NonNull
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private final OccObservableValue<@NonNull Long> contentVersion = Occ.value(0L);

    public OcEngineInventoryInstance(@NonNull String id, @NonNull OcEngineInventory type) {
        this.id = id;
        this.type = type;
        // Structural changes and in-place quantity changes both end in contentChanged(); the
        // stack amount subscriptions are rebuilt from the updated items list on every change, so
        // direct list mutations and access-helper writes follow the same path.
        items.subscribeOnAdd((index, stack) -> contentChanged());
        items.subscribeOnSet((index, stack) -> contentChanged());
        items.subscribeOnRemove(index -> contentChanged());
    }

    // A content change: reconcile the per-stack subscriptions, recompute usedSpace so listeners
    // observe a consistent inventory, then bump the content version (which dispatches listeners).
    private void contentChanged() {
        Set<OcEngineApiItemStack> present = Collections.newSetFromMap(new IdentityHashMap<>());
        present.addAll(items);

        var iterator = stackAmountSubscriptions.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            if (!present.contains(entry.getKey())) {
                entry.getValue().close();
                iterator.remove();
            }
        }
        for (var stack : items) {
            stackAmountSubscriptions.computeIfAbsent(stack,
                    s -> s.getAmount().subscribeOnSet(amount -> contentChanged()));
        }

        OcGggIntegerNumber total = OcEngineAmounts.ZERO;
        for (var stack : items) {
            total = OcEngineAmounts.add(total, stack.getAmount().get().orElseThrow());
        }
        usedSpace = total;

        contentVersion.set(contentVersion.get().orElse(0L) + 1L);
    }
}
