package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactory;
import lombok.NonNull;

/**
 * Component bearer mixin for the factory element — shared by
 * {@code OcEngineApiEntity}/{@code OcEngineApiEntityInstance} and
 * {@code OcEngineApiBuilding}/{@code OcEngineApiBuildingInstance}: the type declares
 * the mounted factory components (parameterized with {@link OcEngineApiFactory}), the
 * instance exposes their live halves (parameterized with the factory instance bound to
 * that type).
 *
 * <p>The parameter is the element type itself rather than an
 * {@code <F, FI extends OcEngineApiInstanceAncestor<F>>} pair: the type side returns
 * type elements and the instance side instance elements, and a single
 * {@code getFactories()} can only serve one element family per host interface.</p>
 *
 * @param <FI> the factory element type this host carries (type component on the type,
 *             live instance on the instance)
 */
public interface OcEngineApiFactoryBearer<FI> {

    /** The factory elements mounted on the host; empty until content mounts them. */
    @NonNull
    OccObservableList<@NonNull FI> getFactories();

}
