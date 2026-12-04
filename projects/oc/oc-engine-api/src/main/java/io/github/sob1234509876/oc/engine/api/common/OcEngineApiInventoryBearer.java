package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventory;
import lombok.NonNull;

/**
 * Component bearer mixin for the inventory element — shared by
 * {@code OcEngineApiEntity}/{@code OcEngineApiEntityInstance} and
 * {@code OcEngineApiBuilding}/{@code OcEngineApiBuildingInstance}: the type declares
 * the mounted inventory components (parameterized with {@link OcEngineApiInventory}),
 * the instance exposes their live halves (parameterized with the inventory instance
 * bound to that type).
 *
 * @param <FI> the inventory element type this host carries (type component on the type,
 *             live instance on the instance)
 */
public interface OcEngineApiInventoryBearer<FI> {

    /** The inventory elements mounted on the host; empty until content mounts them. */
    @NonNull
    OccObservableList<@NonNull FI> getInventories();

}
