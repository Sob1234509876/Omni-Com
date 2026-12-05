package io.github.sob1234509876.oc.engine.api.gt.misc;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasFilter;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;

public interface OcEngineApiInventory extends OcEngineApiTypeAncestor,
        OcEngineApiHasFilter<OcEngineApiItemTag> {

    boolean isInputBus();

    boolean isOutputBus();

    @NonNull
    OcGggIntegerNumber getSize();

}
