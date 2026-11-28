package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiItemTag;

import lombok.Data;
import lombok.NonNull;

import java.net.URL;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.OcEngineApiItemTag}: the tag
 * filter vocabulary of items. The engine systems match tags by {@code getName()}, so content may
 * rebuild tag objects independently as long as the names agree.
 */
@Data
public class OcEngineItemTag implements OcEngineApiItemTag {

    @NonNull
    private String name;

    @NonNull
    private String description;

    private final long creationTime;

    @NonNull
    private URL icon;

}
