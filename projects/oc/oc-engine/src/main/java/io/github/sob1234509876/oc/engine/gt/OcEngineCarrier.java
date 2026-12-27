package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityTag;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrier;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.NonNull;

// Implementation of OcEngineApiCarrier: the type half of the carrier pair. White and black lists
// filter by entity tag name semantics at the system level (a tag matches when its getName() is
// present).
@Data
public class OcEngineCarrier implements OcEngineApiCarrier {

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private final long creationTime;

    // The hold's capacity in crew slots: a carrier takes passengers while the sum of their
    // types' crewSize stays under this maxSize (default one slot).
    @NonNull
    private OcGggIntegerNumber maxSize = OcEngineAmounts.ONE;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiEntityTag> entityWhiteList = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiEntityTag> entityBlackList = Occ.list();

}
