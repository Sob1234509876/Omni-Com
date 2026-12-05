package io.github.sob1234509876.oc.engine.api.gt.misc;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.googology.api.OcGggNaturalNumber;
import lombok.NonNull;

public interface OcEngineApiItemStack extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiItem> {

    @NonNull
    OcGggNaturalNumber getAmount();

    void setAmount(@NonNull OcGggNaturalNumber amount);

}
