package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableValue;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemStack;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

// Implementation of OcEngineApiItemStack: the live half of the item/item-stack pair. Stacks are
// mutable value carriers (amount changes when production or a transfer adds to them); the item
// reference is the type they are an instance of. The amount is an observable value, so quantity
// changes fire a set event on the stack even while the stack stays in the same inventory slot.
@Data
@RequiredArgsConstructor
public class OcEngineItemStack
        implements OcEngineApiItemStack {

    @NonNull
    private final String id;

    @NonNull
    private final OcEngineItem type;

    @NonNull
    private final OccObservableValue<@NonNull OcGggIntegerNumber> amount;

    // Stack id helper for content that does not need globally unique stack identities: builds a
    // stable "stack:<item name>" id from the item.
    @NonNull
    public static String idFor(@NonNull OcEngineItem item) {
        return "stack:" + item.getNameKey();
    }

    // Convenience factory that builds a stack with the generated id and the given amount.
    @NonNull
    public static OcEngineItemStack of(@NonNull OcEngineItem item,
            @NonNull OcGggIntegerNumber amount) {
        return new OcEngineItemStack(idFor(item), item, Occ.value(amount));
    }
}
