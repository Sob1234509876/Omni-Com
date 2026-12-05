package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.OcEngineApiDimension;
import io.github.sob1234509876.oc.engine.api.OcEngineApiPreciseLocation;
import lombok.NonNull;
import lombok.Value;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.OcEngineApiPreciseLocation}: a
 * double tile coordinate inside one dimension — the live position of an entity instance. Tile
 * coordinates stay long (a chunk cell grid), while everything that walks between cells is precise.
 * Pure value object, so two locations of the same dimension and coordinates are interchangeable.
 */
@SuppressWarnings("ClassCanBeRecord")
@Value
public class OcEnginePreciseLocation implements OcEngineApiPreciseLocation {

    @NonNull
    OcEngineApiDimension dimension;

    double x;

    double y;
}
