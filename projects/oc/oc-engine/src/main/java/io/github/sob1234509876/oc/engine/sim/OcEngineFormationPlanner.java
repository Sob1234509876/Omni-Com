package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Lays a group of entities out in a formation and decides who stands where. Ported from the old
 * {@code oc-rts-engine} {@code FormationPlanner}: the planner is a pure function of the units, the
 * anchor, the shape and the spacing — no world, no random and no wall clock. That is what makes a
 * group order reproducible.
 *
 * <p>Assignment is the part that decides whether a group walks as a group or crosses itself: units
 * are considered from the one closest to the anchor outwards and each one takes the free slot nearest
 * to it, with the slot index and the entity id breaking ties. Nobody is sent to the far side of the
 * formation while a closer slot is still free.
 */
public record OcEngineFormationPlanner(double spacingScale) {

    /**
     * Close packed slots are useless below this distance, because bodies would overlap at once.
     */
    public static final double MIN_SPACING = 0.6d;

    /**
     * Default factor between the widest body and the distance between two slots.
     */
    public static final double DEFAULT_SPACING_SCALE = 1.25d;

    /**
     * Radius assumed for a group of units without a definition, so spacing never collapses to zero.
     */
    private static final double FALLBACK_RADIUS = 0.3d;

    public OcEngineFormationPlanner() {
        this(DEFAULT_SPACING_SCALE);
    }

    public OcEngineFormationPlanner {
        if (!(spacingScale > 0d)) {
            throw new IllegalArgumentException("spacingScale must be positive, was " + spacingScale);
        }
    }

    /**
     * Spacing a group of these units should use: the widest body plus room to walk, never below
     * {@link #MIN_SPACING}.
     */
    public double defaultSpacing(@NonNull Collection<OcEngineEntityInstance> units) {
        double maxRadius = 0d;
        for (OcEngineEntityInstance unit : units) {
            maxRadius = Math.max(maxRadius, unit.getType().getRadius());
        }
        if (maxRadius <= 0d) {
            maxRadius = FALLBACK_RADIUS;
        }
        return Math.max(MIN_SPACING, maxRadius * 2d * spacingScale);
    }

    /**
     * Arranges the units in the shape, facing {@code +X}, which is the right default for a list.
     */
    @NonNull
    public OcEngineFormationPlan plan(@NonNull Collection<OcEngineEntityInstance> units,
                                      double anchorX, double anchorY, @NonNull OcEngineFormationShape shape, double spacing) {
        return plan(units, anchorX, anchorY, 0d, shape, spacing);
    }

    /**
     * Arranges the units in the shape, turned so that the formation advances along
     * {@code facingRadians}.
     */
    @NonNull
    public OcEngineFormationPlan plan(@NonNull Collection<OcEngineEntityInstance> units,
                                      double anchorX, double anchorY, double facingRadians, @NonNull OcEngineFormationShape shape,
                                      double spacing) {
        Objects.requireNonNull(shape, "shape");
        List<OcEngineEntityInstance> ordered = new ArrayList<>(units);
        double resolvedSpacing = spacing > 0d ? Math.max(spacing, MIN_SPACING)
                : defaultSpacing(ordered);
        if (ordered.isEmpty()) {
            return new OcEngineFormationPlan(shape, anchorX, anchorY, facingRadians, resolvedSpacing,
                    List.of(), List.of(), Map.of());
        }
        if (shape == OcEngineFormationShape.NONE) {
            // "No arrangement" means every unit keeps the offset it already has.
            List<double[]> offsets = new ArrayList<>(ordered.size());
            Map<String, Integer> slotOfUnit = new LinkedHashMap<>();
            for (int slot = 0; slot < ordered.size(); slot++) {
                OcEngineEntityInstance unit = ordered.get(slot);
                offsets.add(new double[]{xOf(unit) - anchorX, yOf(unit) - anchorY});
                slotOfUnit.put(unit.getId(), slot);
            }
            return new OcEngineFormationPlan(shape, anchorX, anchorY, facingRadians, resolvedSpacing,
                    offsets, ordered, slotOfUnit);
        }

        List<double[]> offsets = slotOffsets(shape, ordered.size(), resolvedSpacing, facingRadians);

        // Closest unit to the anchor first; ties are broken by id so the result does not depend on
        // the order in which the caller happened to collect the units.
        List<OcEngineEntityInstance> byDistance = new ArrayList<>(ordered);
        byDistance.sort(Comparator
                .comparingDouble((OcEngineEntityInstance unit) -> distanceSquared(unit, anchorX, anchorY))
                .thenComparing(OcEngineEntityInstance::getId));

        // Greedy nearest free slot assignment; ties broken by slot index.
        List<OcEngineEntityInstance> assignment = new ArrayList<>(ordered.size());
        Map<String, Integer> slotOfUnit = new LinkedHashMap<>();
        boolean[] taken = new boolean[offsets.size()];
        for (OcEngineEntityInstance unit : byDistance) {
            int bestSlot = -1;
            double bestScore = Double.MAX_VALUE;
            for (int slot = 0; slot < offsets.size(); slot++) {
                if (taken[slot]) {
                    continue;
                }
                double[] offset = offsets.get(slot);
                double slotX = anchorX + offset[0];
                double slotY = anchorY + offset[1];
                double score = distanceSquared(unit, slotX, slotY);
                if (score < bestScore) {
                    bestScore = score;
                    bestSlot = slot;
                }
            }
            taken[bestSlot] = true;
            slotOfUnit.put(unit.getId(), bestSlot);
            assignment.add(unit);
        }
        return new OcEngineFormationPlan(shape, anchorX, anchorY, facingRadians, resolvedSpacing,
                offsets, assignment, slotOfUnit);
    }

    /**
     * Slot offsets for {@code count} units in the canonical frame, rotated by {@code facingRadians}.
     * Every shape is a pure function of the count, so the same shape and count always produce the
     * same pattern.
     */
    @NonNull
    private static List<double[]> slotOffsets(@NonNull OcEngineFormationShape shape, int count,
                                              double spacing, double facingRadians) {
        List<double[]> canonical = new ArrayList<>(count);
        switch (shape) {
            case LINE -> {
                for (int i = 0; i < count; i++) {
                    canonical.add(new double[]{i * spacing, 0d});
                }
            }
            case WEDGE -> {
                // Row per rank; rank r holds r + 1 slots, centred on the direction of travel.
                int placed = 0;
                for (int rank = 0; placed < count; rank++) {
                    int inRank = rank + 1;
                    for (int side = 0; side < inRank && placed < count; side++) {
                        double lateral = (side - (inRank - 1) / 2.0d) * spacing;
                        canonical.add(new double[]{rank * spacing, lateral});
                        placed++;
                    }
                }
            }
            case BLOB -> {
                // Square-ish filled block: rows of the full width, last row truncated.
                int side = (int) Math.ceil(Math.sqrt(count));
                for (int i = 0; i < count; i++) {
                    int row = i / side;
                    int column = i % side;
                    canonical.add(new double[]{row * spacing, (column - (side - 1) / 2.0d) * spacing});
                }
            }
            case RING -> {
                double angleStep = 2d * Math.PI / count;
                double radius = count * spacing / (2d * Math.PI);
                for (int i = 0; i < count; i++) {
                    canonical.add(new double[]{Math.cos(i * angleStep) * radius,
                            Math.sin(i * angleStep) * radius});
                }
            }
            case COLUMN -> {
                for (int i = 0; i < count; i++) {
                    canonical.add(new double[]{(i >> 1) * spacing, (i % 2 == 0 ? -1 : 1) * spacing / 2d});
                }
            }
            case NONE -> {
                // Unreachable (handled above), kept for the exhaustiveness of the switch.
                throw new IllegalStateException("NONE is handled before slot generation");
            }
        }
        if (facingRadians == 0d) {
            return canonical;
        }
        double cos = Math.cos(facingRadians);
        double sin = Math.sin(facingRadians);
        List<double[]> rotated = new ArrayList<>(canonical.size());
        for (double[] offset : canonical) {
            rotated.add(new double[]{offset[0] * cos - offset[1] * sin,
                    offset[0] * sin + offset[1] * cos});
        }
        return rotated;
    }

    private static double distanceSquared(@NonNull OcEngineEntityInstance unit, double x, double y) {
        double dx = xOf(unit) - x;
        double dy = yOf(unit) - y;
        return dx * dx + dy * dy;
    }

    /** The unit's x, or the origin while it has never been placed (null location). */
    private static double xOf(@NonNull OcEngineEntityInstance unit) {
        return unit.getLocation() == null ? 0d : unit.getLocation().getX();
    }

    /** The unit's y, or the origin while it has never been placed (null location). */
    private static double yOf(@NonNull OcEngineEntityInstance unit) {
        return unit.getLocation() == null ? 0d : unit.getLocation().getY();
    }
}
