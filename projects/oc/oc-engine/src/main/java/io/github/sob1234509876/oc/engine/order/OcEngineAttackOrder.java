package io.github.sob1234509876.oc.engine.order;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiAttackOrder;
import io.github.sob1234509876.oc.googology.Natural;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;

/**
 * Implementation of {@link OcEngineApiAttackOrder}: the chase target — an entity or a building
 * instance. Total work defaults to {@link Natural#BEYOND} — a chase is not progress driven, it ends
 * when the target dies — and the timeout defaults to 600 ticks so a lost target cannot wedge the
 * queue forever. The combat side still adds one work unit per marching tick, so progress observers
 * see the pursuit move.
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OcEngineAttackOrder extends OcEngineOrder implements OcEngineApiAttackOrder {

    @NonNull
    private final OcEngineApiInstanceAncestor<?> target;

    public OcEngineAttackOrder(@NonNull String issuer,
            @NonNull OcEngineApiInstanceAncestor<?> target) {
        this(issuer, target, 600L);
    }

    // Hand-written because Lombok cannot generate a constructor that delegates to super(...).
    public OcEngineAttackOrder(@NonNull String issuer,
            @NonNull OcEngineApiInstanceAncestor<?> target, long timeoutTicks) {
        super(issuer, Natural.BEYOND, timeoutTicks);
        this.target = target;
    }

}
