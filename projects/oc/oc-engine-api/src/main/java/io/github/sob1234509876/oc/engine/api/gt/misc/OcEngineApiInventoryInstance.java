package io.github.sob1234509876.oc.engine.api.gt.misc;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiCapacityBearer;
import lombok.NonNull;

public interface OcEngineApiInventoryInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiInventory>,
        OcEngineApiCapacityBearer {

    @NonNull
    OccObservableList<@NonNull OcEngineApiItemStack> getItems();

}
