package io.github.sob1234509876.oc.engine.api.gt.misc;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiEntityFilter;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiFlowDefinition;
import lombok.NonNull;

public interface OcEngineApiPortal extends OcEngineApiTypeAncestor,
        OcEngineApiFlowDefinition,
        OcEngineApiEntityFilter {

    int getRate();

}
