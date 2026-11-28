package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.OcEngineApiTile;

import lombok.Data;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.net.URL;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.OcEngineApiTile}: one terrain kind
 * of a chunk. Tiles are value-like content objects and are shared between all chunks the generator
 * produces, so {@code equals}/{@code hashCode} (Lombok {@code @Data}, value based) decide identity,
 * not object identity.
 */
@Data
@RequiredArgsConstructor
public class OcEngineTile implements OcEngineApiTile {

    @NonNull
    private String name;

    @NonNull
    private String description;

    private final long creationTime;

    @NonNull
    private URL texture;

}
