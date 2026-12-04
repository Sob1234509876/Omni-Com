package io.github.sob1234509876.oc.engine.order;

import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.OcEngineApiPreciseLocation;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiMoveOrder;
import io.github.sob1234509876.oc.googology.Natural;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Implementation of {@link OcEngineApiMoveOrder}: destination plus the mutable waypoint list the
 * engine fills during lazy planning (empty until the order becomes current). Total work starts at
 * zero and is written back as the planned segment count; the timeout defaults to unlimited and the
 * arrival radius to {@link OcEngineApiMoveOrder#DEFAULT_ARRIVAL_RADIUS}.
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OcEngineMoveOrder extends OcEngineOrder implements OcEngineApiMoveOrder {

    @NonNull
    private final OcEngineApiLocation destination;

    /** Written by the engine's lazy planning; stays empty while the order waits in the queue. */
    @EqualsAndHashCode.Exclude
    @NonNull
    private List<@NonNull OcEngineApiPreciseLocation> waypoints = new ArrayList<>();

    @EqualsAndHashCode.Exclude
    private double arrivalRadius = DEFAULT_ARRIVAL_RADIUS;

    /** Unlimited move: the walk fails on its own when the goal is walled in. */
    public OcEngineMoveOrder(@NonNull String issuer, @NonNull OcEngineApiLocation destination) {
        this(issuer, destination, 0L);
    }

    // Hand-written because Lombok cannot generate a constructor that delegates to super(...).
    public OcEngineMoveOrder(@NonNull String issuer, @NonNull OcEngineApiLocation destination,
            long timeoutTicks) {
        super(issuer, Natural.ZERO, timeoutTicks);
        this.destination = destination;
    }

    public OcEngineMoveOrder(@NonNull String issuer, @NonNull OcEngineApiLocation destination,
            long timeoutTicks, double arrivalRadius) {
        this(issuer, destination, timeoutTicks);
        this.arrivalRadius = arrivalRadius;
    }

}
