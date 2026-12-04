package io.github.sob1234509876.oc.engine.api.order;

import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.OcEngineApiPreciseLocation;
import lombok.NonNull;
import org.jetbrains.annotations.Range;

import java.util.List;

/**
 * Walk to a tile. Planning is lazy: the waypoints list is empty while the order waits in the
 * pending queue, and the engine runs its path finder when the order becomes current, writing the
 * tile centre waypoints (and the total work = segment count) back onto the order. Consumers then
 * step along the waypoints one segment per stretch, adding one work unit per finished segment.
 */
public interface OcEngineApiMoveOrder extends OcEngineApiOrder {

    /** Arrival tolerance applied when no explicit radius was given: within 0.75 tiles of the goal. */
    double DEFAULT_ARRIVAL_RADIUS = 0.75d;

    /** The destination tile inside its dimension; the walk targets the tile centre. */
    @NonNull
    OcEngineApiLocation getDestination();

    /**
     * The planned route as precise tile centre waypoints, the destination centre last. Empty until
     * the engine planned the route (lazy planning on becoming current); implementations must hand
     * out the mutable list the engine writes into.
     */
    @NonNull
    List<@NonNull OcEngineApiPreciseLocation> getWaypoints();

    /** Distance to the final waypoint at which the order counts as arrived. */
    @Range(from = 0, to = 1)
    double getArrivalRadius();

}
