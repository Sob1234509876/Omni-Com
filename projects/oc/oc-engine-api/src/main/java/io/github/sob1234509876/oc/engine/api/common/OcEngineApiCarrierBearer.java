package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrier;
import lombok.NonNull;

/**
 * Component bearer mixin for the carrier element — shared by
 * {@code OcEngineApiEntity}/{@code OcEngineApiEntityInstance} and
 * {@code OcEngineApiBuilding}/{@code OcEngineApiBuildingInstance}: the type declares
 * the mounted carrier components (parameterized with {@link OcEngineApiCarrier}), the
 * instance exposes their live halves (parameterized with the carrier instance bound to
 * that type).
 *
 * @param <FI> the carrier element type this host carries (type component on the type,
 *             live instance on the instance)
 */
public interface OcEngineApiCarrierBearer<FI> {

    /** The carrier elements mounted on the host; empty until content mounts them. */
    @NonNull
    OccObservableList<@NonNull FI> getCarriers();

}
