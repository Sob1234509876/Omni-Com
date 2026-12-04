package io.github.sob1234509876.oc.engine.api.common.container;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortalInstance;
import lombok.NonNull;

public interface OcEngineApiPortalContainer {

    @NonNull
    OccObservableList<@NonNull OcEngineApiPortalInstance> getPortals();

}
