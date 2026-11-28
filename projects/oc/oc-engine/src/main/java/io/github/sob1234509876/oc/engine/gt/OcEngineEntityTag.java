package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityTag;

import lombok.Data;
import lombok.NonNull;

import java.net.URL;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityTag}: the tag
 * filter vocabulary of entities and the white/black lists of carriers and portals. Matched by
 * {@code getName()} in the engine systems.
 */
@Data
public class OcEngineEntityTag implements OcEngineApiEntityTag {

    @NonNull
    private String name;

    @NonNull
    private String description;

    private final long creationTime;

    @NonNull
    private URL icon;

}
