package io.github.sob1234509876.oc.engine.api.common.container;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiAction;
import lombok.NonNull;

public interface OcEngineApiActionContainer {

    @NonNull
    OccObservableList<@NonNull OcEngineApiAction> getActions();

}
