package io.github.sob1234509876.oc.engine.api.gt.misc;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.OcEngineApiEntityFilter;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.NonNull;

public interface OcEngineApiCarrier extends OcEngineApiTypeAncestor,
        OcEngineApiEntityFilter {

    @NonNull
    NaturalNumber getMaxSize();

}
