package io.github.sob1234509876.oc.engine.api.common.container;

import io.github.sob1234509876.oc.collection.OccObservableList;
import lombok.NonNull;

public interface OcEngineApiTagContainer<T> {

    @NonNull
    OccObservableList<@NonNull T> getTags();

}
