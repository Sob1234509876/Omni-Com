package io.github.sob1234509876.oc.engine.api.ancestor;

import lombok.NonNull;

// The "what is it" contract every content type carries. The name and description are lang
// keys (e.g. "oc.engine.entity.player"), not display text: the display strings live in the
// registered language packs and the consuming side resolves them per language.
public interface OcEngineApiTypeAncestor {

    @NonNull
    String getNameKey();

    @NonNull
    String getDescriptionKey();

    long getCreationTime();

}
