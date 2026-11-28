package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityTag;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiCarrier;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.NonNull;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.OcEngineApiCarrier}: the type
 * half of the carrier pair. White and black lists filter by entity tag name semantics at the system
 * level (a tag matches when its {@code getName()} is present).
 */
@Data
public class OcEngineCarrier implements OcEngineApiCarrier {

    @NonNull
    private String name;

    @NonNull
    private String description;

    private final long creationTime;

    @NonNull
    private NaturalNumber maxSize = Natural.ONE;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiEntityTag> entityWhiteList = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiEntityTag> entityBlackList = Occ.list();

}
