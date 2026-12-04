package io.github.sob1234509876.oc.engine.api.common.field;

import io.github.sob1234509876.oc.collection.OccObservableList;
import lombok.NonNull;

public interface OcEngineApiHasFilter<T> {

    @NonNull
    OccObservableList<@NonNull T> getEntityWhiteList();

    @NonNull
    OccObservableList<@NonNull T> getEntityBlackList();

}
