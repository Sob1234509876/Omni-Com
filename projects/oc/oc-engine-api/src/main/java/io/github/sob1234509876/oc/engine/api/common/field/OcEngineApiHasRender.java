package io.github.sob1234509876.oc.engine.api.common.field;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import lombok.NonNull;

public interface OcEngineApiHasRender {

    @NonNull
    OcEngineApiRender getRender();

}
