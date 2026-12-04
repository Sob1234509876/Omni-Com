package io.github.sob1234509876.oc.engine.api.gt.misc;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasFilter;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityTag;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.NonNull;

public interface OcEngineApiCarrier extends OcEngineApiTypeAncestor,
        OcEngineApiHasFilter<OcEngineApiEntityTag> {

    @NonNull
    NaturalNumber getMaxSize();

}
