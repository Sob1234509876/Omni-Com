package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import lombok.NonNull;

import java.util.List;
import java.util.Map;

// The result of one OcEngineFormationPlanner#plan call: the slot offsets in walk order, the units
// assigned to them in that same order, and the slot index per unit id. Pure data, no world
// back-reference.
//
// offsets    Slot offsets relative to the anchor, in canonical (pre-rotation) frame.
// units      The units in slot order; slot i belongs to units.get(i).
// slotOfUnit Slot index per entity id, for diagnostics and tests.
public record OcEngineFormationPlan(@NonNull OcEngineFormationShape shape, double anchorX, double anchorY,
                                    double facingRadians, double spacing, @NonNull List<double[]> offsets,
                                    @NonNull List<OcEngineEntityInstance> units,
                                    @NonNull Map<String, Integer> slotOfUnit) {

}
