package io.github.sob1234509876.oc.engine.api.common.field;

import lombok.NonNull;

public interface OcEngineApiHasLocation<L> {

    @NonNull
    L getLocation();

    void setLocation(@NonNull L location);

}
