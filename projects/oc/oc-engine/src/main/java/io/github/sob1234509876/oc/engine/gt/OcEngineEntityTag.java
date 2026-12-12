package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityTag;
import lombok.Data;
import lombok.NonNull;

import java.net.URL;

// Implementation of OcEngineApiEntityTag: the tag filter vocabulary of entities and the
// white/black lists of carriers and portals. Matched by getName() in the engine systems.
@Data
public class OcEngineEntityTag implements OcEngineApiEntityTag {

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private final long creationTime;

    @NonNull
    private URL icon;

}
