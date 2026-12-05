package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityTag;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortal;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.NonNull;

// Implementation of OcEngineApiPortal: the type half of the portal pair. rate is the flow cost of
// moving one entity through the portal.
@Data
public class OcEnginePortal implements OcEngineApiPortal {

    @NonNull
    private String name;

    @NonNull
    private String description;

    private final long creationTime;

    @NonNull
    private OcGggIntegerNumber maxFlow = OcEngineAmounts.ONE;

    @NonNull
    private OcGggIntegerNumber flowRegenerationRate = OcEngineAmounts.ZERO;

    private int rate = 1;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiEntityTag> entityWhiteList = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiEntityTag> entityBlackList = Occ.list();

}
