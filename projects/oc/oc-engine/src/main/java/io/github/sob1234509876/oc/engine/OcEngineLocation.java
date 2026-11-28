package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.OcEngineApiDimension;
import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import lombok.Data;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.OcEngineApiLocation}: a long tile
 * coordinate inside one dimension, used as the destination of a portal and as the anchor of build
 * orders.
 */
@Data
@RequiredArgsConstructor
public class OcEngineLocation implements OcEngineApiLocation {

    @NonNull
    private OcEngineApiDimension dimension;

    private final long x;

    private final long y;
}
