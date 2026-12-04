package io.github.sob1234509876.oc.engine.api.common.field;

import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import lombok.NonNull;

public interface OcEngineApiInventoryHasEndpoints {

    @NonNull
    OcEngineApiInventoryInstance getOutput();

    @NonNull
    OcEngineApiInventoryInstance getInput();

}
