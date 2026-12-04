package io.github.sob1234509876.oc.engine.api.gt.misc;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiIconBearer;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiRenderable;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiTagged;

public interface OcEngineApiItem extends OcEngineApiTypeAncestor,
        OcEngineApiIconBearer,
        OcEngineApiTagged<OcEngineApiItemTag> {
}
