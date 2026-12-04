package io.github.sob1234509876.oc.engine.api.common.container;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import lombok.NonNull;

public interface OcEngineApiInventoryContainer {

    @NonNull
    OccObservableList<@NonNull OcEngineApiInventoryInstance> getInventories();

}
