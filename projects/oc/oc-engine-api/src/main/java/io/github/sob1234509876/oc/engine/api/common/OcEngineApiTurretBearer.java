package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;
import lombok.NonNull;

/**
 * Component bearer mixin for the turret element — shared by
 * {@code OcEngineApiEntity}/{@code OcEngineApiEntityInstance} and
 * {@code OcEngineApiBuilding}/{@code OcEngineApiBuildingInstance}: the type declares
 * the mounted turret components (parameterized with {@link OcEngineApiTurret}), the
 * instance exposes their live halves (parameterized with the turret instance bound to
 * that type).
 *
 * @param <FI> the turret element type this host carries (type component on the type,
 *             live instance on the instance)
 */
public interface OcEngineApiTurretBearer<FI> {

    /** The turret elements mounted on the host; empty until content mounts them. */
    @NonNull
    OccObservableList<@NonNull FI> getTurrets();

}
