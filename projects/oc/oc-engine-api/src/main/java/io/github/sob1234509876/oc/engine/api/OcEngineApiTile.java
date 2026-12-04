package io.github.sob1234509876.oc.engine.api;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasRender;
import io.github.sob1234509876.oc.engine.api.common.container.OcEngineApiTagContainer;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasTexture;

public interface OcEngineApiTile extends OcEngineApiTypeAncestor,
        OcEngineApiHasTexture,
        OcEngineApiHasRender,
        OcEngineApiTagContainer<OcEngineApiTileTag> {
}
