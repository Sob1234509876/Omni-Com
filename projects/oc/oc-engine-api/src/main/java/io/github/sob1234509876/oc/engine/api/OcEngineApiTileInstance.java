package io.github.sob1234509876.oc.engine.api;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuildingInstance;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.net.URL;
import java.util.Optional;

public interface OcEngineApiTileInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiTile> {

    @NonNull
    Optional<@Nullable OcEngineApiBuildingInstance> getBuilding();

}
