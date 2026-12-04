package io.github.sob1234509876.oc.engine.api;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiRenderable;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiTagged;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiTextured;

public interface OcEngineApiTile extends OcEngineApiTypeAncestor,
        OcEngineApiTextured,
        OcEngineApiRenderable,
        OcEngineApiTagged<OcEngineApiTileTag> {
}
