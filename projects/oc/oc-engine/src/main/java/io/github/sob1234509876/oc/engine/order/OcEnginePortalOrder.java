package io.github.sob1234509876.oc.engine.order;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

// Implementation of the "walk up to the gate, then go through" order (the ENTER_PORTAL
// command). The executor first walks to target — a free tile in the ring around the gate's
// footprint, picked by the issuer so a group spreads over different tiles — along a route this
// order owns like a chase route (never in the queue), then sends itself through the portal. A
// null target is an order that can never arrive: it fails on its first tick.
//
// The outcome is never silent: no destination, a refused tag, a portal that left the world, an
// unreachable or wedged walk all end the order as "failed"; an empty flow budget waits for the
// recharge instead, bounded by FLOW_WAIT_TICKS, and ends as "timeout" when the budget never
// came back. The walk itself has no time budget (the movement system's stall budget ends a
// doomed walk), so a long legitimate approach is not cut off.
//
// Both halves are movement class (OcEngineOrderFamilies): a preemptive order drops the walk and
// the pending send alike.
@Data
@EqualsAndHashCode(callSuper = true)
public class OcEnginePortalOrder extends OcEngineOrder implements OcEngineApiOrder {

    // How long an executor standing at the gate may wait for the flow budget to recharge.
    public static final long FLOW_WAIT_TICKS = 600L;

    // Arrival tolerance at the target tile centre, the move orders' default.
    public static final double ARRIVAL_RADIUS = 0.75d;

    @NonNull
    private final OcEnginePortalInstance portal;

    // The ring tile around the gate the executor walks to; null when the gate is sealed in.
    @Nullable
    private final OcEngineApiLocation target;

    // The walking half's route, planned lazily on the order's first tick; null until then and
    // once the executor arrived.
    @EqualsAndHashCode.Exclude
    @Nullable
    private OcEngineMoveOrder route;

    // Whether the executor stands at the target (the send half runs from here on).
    private boolean arrived;

    // The tick the send half first found the budget empty; -1 while not waiting.
    @EqualsAndHashCode.Exclude
    private long waitingSince = -1L;

    public OcEnginePortalOrder(@NonNull String issuer, @NonNull OcEnginePortalInstance portal,
            @Nullable OcEngineApiLocation target) {
        super(issuer, OcEngineAmounts.ZERO, 0L);
        this.portal = portal;
        this.target = target;
    }

}
