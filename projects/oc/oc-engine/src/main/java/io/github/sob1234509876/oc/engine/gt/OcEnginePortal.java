package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityTag;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortal;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.net.URL;

// Implementation of OcEngineApiPortal: the type half of the portal pair. rate is the flow cost of
// moving one entity through the portal.
@Data
public class OcEnginePortal implements OcEngineApiPortal {

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private final long creationTime;

    // The portal's texture URL; null until content wires a real asset.
    @Nullable
    private URL texture = null;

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
