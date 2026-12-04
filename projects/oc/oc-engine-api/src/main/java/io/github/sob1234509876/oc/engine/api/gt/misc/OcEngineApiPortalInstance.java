package io.github.sob1234509876.oc.engine.api.gt.misc;

import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiFlowBearer;
import lombok.NonNull;

public interface OcEngineApiPortalInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiPortal>,
        OcEngineApiFlowBearer {

    @NonNull
    OcEngineApiLocation getDestination();

    void setDestination(@NonNull OcEngineApiLocation destination);

}
