package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiItemStack;

import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.OcEngineApiItemStack}: the live
 * half of the item/item-stack pair. Stacks are mutable value carriers ({@code amount} changes when
 * production or a transfer adds to them); the item reference is the type they are an instance of.
 */
@Data
@RequiredArgsConstructor
public class OcEngineItemStack
        implements OcEngineApiItemStack {

    @NonNull
    private final String id;

    @NonNull
    private final OcEngineItem type;

    @NonNull
    private NaturalNumber amount;

    /**
     * Stack id helper for content that does not need globally unique stack identities: builds a
     * stable {@code "stack:<item name>"} id from the item.
     */
    @NonNull
    public static String idFor(@NonNull OcEngineItem item) {
        return "stack:" + item.getName();
    }

    /**
     * Convenience factory that builds a stack with the generated id and the given amount.
     */
    @NonNull
    public static OcEngineItemStack of(@NonNull OcEngineItem item, @NonNull NaturalNumber amount) {
        return new OcEngineItemStack(idFor(item), item, amount);
    }
}
