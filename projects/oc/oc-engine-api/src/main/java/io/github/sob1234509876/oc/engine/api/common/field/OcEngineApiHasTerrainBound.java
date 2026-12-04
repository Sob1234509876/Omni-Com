package io.github.sob1234509876.oc.engine.api.common.field;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTileTag;
import lombok.NonNull;

public interface OcEngineApiHasTerrainBound {

    @NonNull
    OccObservableList<@NonNull OcEngineApiTileTag> getTilesCanBeOn();

}
