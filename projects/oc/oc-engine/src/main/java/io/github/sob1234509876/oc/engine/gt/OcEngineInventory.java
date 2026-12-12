package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventory;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemTag;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.NonNull;

// Implementation of OcEngineApiInventory: the type half of the inventory pair. The size is a
// capacity in items; the white and black lists filter by item tag name semantics at the system
// level. The default size is the exact BEYOND sentinel (effectively unbounded), matching the old
// unbounded inventory default.
@Data
public class OcEngineInventory implements OcEngineApiInventory {

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private final long creationTime;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiItemTag> entityWhiteList = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiItemTag> entityBlackList = Occ.list();

    private boolean inputBus;

    private boolean outputBus;

    @NonNull
    private OcGggIntegerNumber size = OcEngineAmounts.BEYOND;

}
