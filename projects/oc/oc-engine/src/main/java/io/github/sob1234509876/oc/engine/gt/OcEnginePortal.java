package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityTag;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiPortal;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.NonNull;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.OcEngineApiPortal}: the type
 * half of the portal pair. {@code rate} is the flow cost of moving one entity through the portal.
 */
@Data
public class OcEnginePortal implements OcEngineApiPortal {

    @NonNull
    private String name;

    @NonNull
    private String description;

    private final long creationTime;

    @NonNull
    private NaturalNumber maxFlow = Natural.ONE;

    @NonNull
    private NaturalNumber flowRegenerationRate = Natural.ZERO;

    private int rate = 1;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiEntityTag> entityWhiteList = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiEntityTag> entityBlackList = Occ.list();

}
