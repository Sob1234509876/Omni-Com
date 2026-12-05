package io.github.sob1234509876.oc.engine.api.gt.logistic;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.googology.api.OcGggNaturalNumber;
import lombok.NonNull;

public interface OcEngineApiPipeInstance extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiPipe> {

    @NonNull
    OcEngineApiInventoryInstance getOutput();

    @NonNull
    OcGggNaturalNumber getFlow();

    void setFlow(@NonNull OcGggNaturalNumber flow);

}
