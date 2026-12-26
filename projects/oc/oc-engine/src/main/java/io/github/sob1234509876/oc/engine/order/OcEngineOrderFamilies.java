package io.github.sob1234509876.oc.engine.order;

import io.github.sob1234509876.oc.engine.api.order.OcEngineApiAttackMoveOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiAttackOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiMoveOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import lombok.NonNull;

// Which orders belong to the movement family — the ones a right click issued with interrupt
// semantics replaces (see OcEngineOrderQueue#interrupt): the walks, the attack move, the chase
// and the portal approach. Production, construction, loading and transfer orders are not: they
// stay in the queue untouched.
public final class OcEngineOrderFamilies {

    private OcEngineOrderFamilies() {
    }

    public static boolean isMovement(@NonNull OcEngineApiOrder order) {
        return order instanceof OcEngineApiMoveOrder
                || order instanceof OcEngineApiAttackMoveOrder
                || order instanceof OcEngineApiAttackOrder
                || order instanceof OcEnginePortalOrder;
    }

}
