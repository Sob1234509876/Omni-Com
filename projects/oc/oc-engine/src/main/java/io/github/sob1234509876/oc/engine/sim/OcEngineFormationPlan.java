package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import lombok.Data;
import lombok.NonNull;

import java.util.List;
import java.util.Map;

/**
 * The result of one {@link OcEngineFormationPlanner#plan} call: the slot offsets in walk order, the
 * units assigned to them in that same order, and the slot index per unit id. Pure data, no world
 * back-reference. Ported from the old {@code oc-rts-engine} {@code FormationPlan}.
 */
@Data
public class OcEngineFormationPlan {

    @NonNull
    private final OcEngineFormationShape shape;

    private final double anchorX;

    private final double anchorY;

    private final double facingRadians;

    private final double spacing;

    /** Slot offsets relative to the anchor, in canonical (pre-rotation) frame. */
    @NonNull
    private final List<double[]> offsets;

    /** The units in slot order; slot {@code i} belongs to {@code units.get(i)}. */
    @NonNull
    private final List<OcEngineEntityInstance> units;

    /** Slot index per entity id, for diagnostics and tests. */
    @NonNull
    private final Map<String, Integer> slotOfUnit;
}
