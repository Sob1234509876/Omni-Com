package io.github.sob1234509876.oc.engine.api.common.container;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBulletInstance;
import lombok.NonNull;

public interface OcEngineApiAntiBulletContainer {

    @NonNull
    OccObservableList<@NonNull OcEngineAntiBulletInstance> getAntiBullet();

}
