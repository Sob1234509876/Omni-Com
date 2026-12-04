package io.github.sob1234509876.oc.engine.api.common;

import lombok.NonNull;

/**
 * Shared mixin for every instance that sits at a location — shared by
 * {@code OcEngineApiEntityInstance} (at an {@code OcEngineApiPreciseLocation}) and
 * {@code OcEngineApiBuildingInstance} (at an {@code OcEngineApiLocation}).
 *
 * <p>The type parameter is deliberately unbounded: the precise location carries
 * {@code double} coordinates while the tile location carries {@code long} ones, so the
 * two are sibling contracts and neither can bound the other.</p>
 *
 * @param <L> the location flavor this instance lives at
 */
public interface OcEngineApiLocated<L> {

    /** The instance's current location; never {@code null}. */
    @NonNull
    L getLocation();

    /** Teleports the instance to the given location. */
    void setLocation(@NonNull L location);

}
