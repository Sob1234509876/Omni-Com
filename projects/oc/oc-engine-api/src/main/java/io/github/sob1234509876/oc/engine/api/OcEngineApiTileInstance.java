package io.github.sob1234509876.oc.engine.api;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuildingInstance;
import lombok.NonNull;

import java.util.Optional;

public interface OcEngineApiTileInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiTile> {

    @NonNull
    Optional<OcEngineApiBuildingInstance> getBuilding();

}
