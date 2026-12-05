package io.github.sob1234509876.oc.engine.api.gt.misc;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;

public interface OcEngineApiItemStack extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiItem> {

    @NonNull
    OcGggIntegerNumber getAmount();

    void setAmount(@NonNull OcGggIntegerNumber amount);

}
