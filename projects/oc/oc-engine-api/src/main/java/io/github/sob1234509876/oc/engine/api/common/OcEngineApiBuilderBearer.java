package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilder;
import lombok.NonNull;

/**
 * Component bearer mixin for the builder element — shared by
 * {@code OcEngineApiEntity}/{@code OcEngineApiEntityInstance} and
 * {@code OcEngineApiBuilding}/{@code OcEngineApiBuildingInstance}: the type declares
 * the mounted builder components (parameterized with {@link OcEngineApiBuilder}), the
 * instance exposes their live halves (parameterized with the builder instance bound to
 * that type).
 *
 * @param <FI> the builder element type this host carries (type component on the type,
 *             live instance on the instance)
 */
public interface OcEngineApiBuilderBearer<FI> {

    /** The builder elements mounted on the host; empty until content mounts them. */
    @NonNull
    OccObservableList<@NonNull FI> getBuilders();

}
