package io.github.sob1234509876.oc.engine.api.gt.production;

import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import lombok.NonNull;

public interface OcEngineApiBuildOrder {

    @NonNull
    OcEngineApiBuildRecipe getRecipe();

    @NonNull
    OcEngineApiLocation getLocation();

    @NonNull
    OcEngineApiInventoryInstance getOutput();

    @NonNull
    OcEngineApiInventoryInstance getInput();

}
