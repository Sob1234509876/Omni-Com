package io.github.sob1234509876.oc.engine.api.common.container;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactoryInstance;
import lombok.NonNull;

public interface OcEngineApiFactoryContainer {

    @NonNull
    OccObservableList<@NonNull OcEngineApiFactoryInstance> getFactories();

}
