package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import lombok.NonNull;

import java.util.List;
import java.util.Map;

/**
 * The result of one {@link OcEngineFormationPlanner#plan} call: the slot offsets in walk order, the
 * units assigned to them in that same order, and the slot index per unit id. Pure data, no world
 * back-reference. Ported from the old {@code oc-rts-engine} {@code FormationPlan}.
 *
 * @param offsets    Slot offsets relative to the anchor, in canonical (pre-rotation) frame.
 * @param units      The units in slot order; slot {@code i} belongs to {@code units.get(i)}.
 * @param slotOfUnit Slot index per entity id, for diagnostics and tests.
 */
public record OcEngineFormationPlan(@NonNull OcEngineFormationShape shape, double anchorX, double anchorY,
                                    double facingRadians, double spacing, @NonNull List<double[]> offsets,
                                    @NonNull List<OcEngineEntityInstance> units,
                                    @NonNull Map<String, Integer> slotOfUnit) {

}
