package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBullet;
import lombok.NonNull;

/**
 * Component bearer mixin for the anti-bullet element — shared by
 * {@code OcEngineApiEntity}/{@code OcEngineApiEntityInstance} and
 * {@code OcEngineApiBuilding}/{@code OcEngineApiBuildingInstance}: the type declares
 * the mounted anti projectile batteries (parameterized with {@link OcEngineAntiBullet}),
 * the instance exposes their live halves (parameterized with the anti-bullet instance
 * bound to that type).
 *
 * @param <FI> the anti-bullet element type this host carries (type component on the
 *             type, live instance on the instance)
 */
public interface OcEngineApiAntiBulletBearer<FI> {

    /** The anti projectile batteries mounted on the host; empty until content mounts them. */
    @NonNull
    OccObservableList<@NonNull FI> getAntiBullet();

}
