package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemStack;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

/**
 * Implementation of {@link OcEngineApiInventoryInstance}:
 * the live half of the inventory pair. The engine keeps {@code usedSpace} in sync with the sum of
 * the stack amounts; every mutation path goes through the inventory access helpers so the
 * observable {@code items} list fires for the server push.
 *
 * <p>The generated constructor takes only the identity fields without the type deep copy; prefer
 * the factory in the root package, which fills used space from the type.
 */
@Data
@RequiredArgsConstructor
public class OcEngineInventoryInstance
        implements OcEngineApiInventoryInstance {

    @NonNull
    private final String id;

    @NonNull
    private final OcEngineInventory type;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiItemStack> items = Occ.list();

    @NonNull
    private NaturalNumber usedSpace = Natural.ZERO;
}
