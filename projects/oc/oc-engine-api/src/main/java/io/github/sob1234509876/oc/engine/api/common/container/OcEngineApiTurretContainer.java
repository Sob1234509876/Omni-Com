package io.github.sob1234509876.oc.engine.api.common.container;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurretInstance;
import lombok.NonNull;

public interface OcEngineApiTurretContainer {

    @NonNull
    OccObservableList<@NonNull OcEngineApiTurretInstance> getTurrets();

}
