package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiItemTag;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiInventory;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.NonNull;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.OcEngineApiInventory}: the type
 * half of the inventory pair. The size is a capacity in items; the white and black lists filter by
 * item tag name semantics at the system level.
 */
@Data
public class OcEngineInventory implements OcEngineApiInventory {

    @NonNull
    private String name;

    @NonNull
    private String description;

    private final long creationTime;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiItemTag> itemWhiteList = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiItemTag> itemBlackList = Occ.list();

    private boolean inputBus;

    private boolean outputBus;

    @NonNull
    private NaturalNumber size = Natural.BEYOND;

}
