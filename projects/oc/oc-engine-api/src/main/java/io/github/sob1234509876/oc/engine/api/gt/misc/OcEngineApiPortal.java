package io.github.sob1234509876.oc.engine.api.gt.misc;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasFilter;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasFlowLimit;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityTag;

public interface OcEngineApiPortal extends OcEngineApiTypeAncestor,
        OcEngineApiHasFlowLimit,
        OcEngineApiHasFilter<OcEngineApiEntityTag> {

    int getRate();

}
