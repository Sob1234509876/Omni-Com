package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.engine.sim.OcEnginePathFinder;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

// The formation slots of a group move — the classic RTS box formation, computed once when the
// command arrives and then static: every entity gets its own slot around the target point and
// walks there on its own (the engine's move order per entity), so the group keeps its shape on
// the way across open ground and stands in a tidy grid when it arrives instead of every unit
// piling onto the clicked tile.
//
// The grid is laid out like StarCraft's / Warcraft's box: columns side by side across the
// direction of travel, rows one behind the other along it, the whole box centred on the target
// point. Units keep their relative order — left units take left slots, the front units take the
// front rows — by sorting units and slots by the same (lateral, longitudinal) key, so nobody has
// to cross a neighbour to reach a slot. Slots that fall on water, rock or a building footprint
// are nudged to the nearest free walkable tile (first ring outward), so a formation on a narrow
// shore still lands every unit somewhere it can stand.
//
// Pure geometry + the engine's passability view; no engine state is touched and the result is
// deterministic for a given input order.
public final class OcServerFormationService {

    // Gap kept between slot tiles: the widest body in the group plus a little air, floored at one
    // tile so a group of small bodies still reads as a formation rather than a clump.
    private static final double SLOT_GAP_TILES = 0.4d;
    private static final double MIN_SLOT_SPACING = 1d;
    // How far a slot may be nudged off an unwalkable tile, in tiles.
    private static final int NUDGE_RADIUS = 6;

    private OcServerFormationService() {
    }

    // The tile slot for every unit, aligned with the input order. unitPositions holds (x, y,
    // radius) per unit in world tiles; targetX/targetY is the clicked point the box centres on.
    @NonNull
    public static List<long[]> slots(@NonNull List<double[]> unitPositions, double targetX,
            double targetY, @NonNull OcEnginePathFinder.OcEnginePassability passability) {
        int count = unitPositions.size();
        List<long[]> out = new ArrayList<>(count);
        if (count == 0) {
            return out;
        }
        double maxRadius = 0d;
        double sumX = 0d;
        double sumY = 0d;
        for (double[] unit : unitPositions) {
            maxRadius = Math.max(maxRadius, unit[2]);
            sumX += unit[0];
            sumY += unit[1];
        }
        double centreX = sumX / count;
        double centreY = sumY / count;
        double dirX = targetX - centreX;
        double dirY = targetY - centreY;
        double length = Math.hypot(dirX, dirY);
        if (length < 1e-6d) {
            dirX = 1d;
            dirY = 0d;
        } else {
            dirX /= length;
            dirY /= length;
        }
        // Lateral axis: to the left of the direction of travel.
        double leftX = -dirY;
        double leftY = dirX;

        double spacing = Math.max(MIN_SLOT_SPACING, maxRadius * 2d + SLOT_GAP_TILES);
        int columns = (int) Math.ceil(Math.sqrt(count));
        int rows = (int) Math.ceil((double) count / columns);

        // Slot positions: row 0 is the front row (furthest along the direction of travel), column
        // 0 the leftmost. The box is centred on the target point.
        List<double[]> slotPositions = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            int row = index / columns;
            int column = index % columns;
            double lateral = (column - (columns - 1) / 2d) * spacing;
            double longitudinal = ((rows - 1) / 2d - row) * spacing;
            slotPositions.add(new double[]{
                    targetX + leftX * lateral + dirX * longitudinal,
                    targetY + leftY * lateral + dirY * longitudinal});
        }

        // Pair units and slots by the same (lateral, longitudinal) order: unit order is
        // left-to-right then front-to-back; slot order is the same.
        final double originX = centreX;
        final double originY = centreY;
        final double axisLeftX = leftX;
        final double axisLeftY = leftY;
        final double axisDirX = dirX;
        final double axisDirY = dirY;
        List<Integer> unitOrder = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            unitOrder.add(index);
        }
        unitOrder.sort(Comparator
                .comparingDouble((Integer index) -> lateralOf(unitPositions.get(index), originX,
                        originY, axisLeftX, axisLeftY))
                .thenComparingDouble(index -> -longitudinalOf(unitPositions.get(index), originX,
                        originY, axisDirX, axisDirY)));
        List<Integer> slotOrder = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            slotOrder.add(index);
        }
        slotOrder.sort(Comparator
                .comparingDouble((Integer index) -> lateralOf(slotPositions.get(index), targetX,
                        targetY, axisLeftX, axisLeftY))
                .thenComparingDouble(index -> -longitudinalOf(slotPositions.get(index), targetX,
                        targetY, axisDirX, axisDirY)));

        long[][] slots = new long[count][];
        Set<Long> used = new LinkedHashSet<>();
        for (int rank = 0; rank < count; rank++) {
            double[] position = slotPositions.get(slotOrder.get(rank));
            slots[unitOrder.get(rank)] = nearestFreeTile(position[0], position[1], passability, used);
        }
        for (long[] slot : slots) {
            out.add(slot);
        }
        return out;
    }

    private static double lateralOf(double[] point, double originX, double originY, double leftX,
            double leftY) {
        return (point[0] - originX) * leftX + (point[1] - originY) * leftY;
    }

    private static double longitudinalOf(double[] point, double originX, double originY,
            double dirX, double dirY) {
        return (point[0] - originX) * dirX + (point[1] - originY) * dirY;
    }

    // The walkable tile nearest to (worldX, worldY) that no earlier slot took: the exact tile
    // first, then rings outward up to NUDGE_RADIUS. Falls back to the exact tile when every ring
    // is blocked (the caller's reachability gate then refuses the command).
    @NonNull
    private static long[] nearestFreeTile(double worldX, double worldY,
            @NonNull OcEnginePathFinder.OcEnginePassability passability, @NonNull Set<Long> used) {
        int baseX = (int) Math.floor(worldX);
        int baseY = (int) Math.floor(worldY);
        for (int radius = 0; radius <= NUDGE_RADIUS; radius++) {
            long[] best = null;
            double bestDistance = Double.MAX_VALUE;
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dy)) != radius) {
                        continue;
                    }
                    int tileX = baseX + dx;
                    int tileY = baseY + dy;
                    if (!passability.passable(tileX, tileY) || used.contains(key(tileX, tileY))) {
                        continue;
                    }
                    double distance = Math.hypot(tileX + 0.5d - worldX, tileY + 0.5d - worldY);
                    if (distance < bestDistance) {
                        best = new long[]{tileX, tileY};
                        bestDistance = distance;
                    }
                }
            }
            if (best != null) {
                used.add(key((int) best[0], (int) best[1]));
                return best;
            }
        }
        used.add(key(baseX, baseY));
        return new long[]{baseX, baseY};
    }

    private static long key(int tileX, int tileY) {
        return ((long) tileX << 32) ^ (tileY & 0xffffffffL);
    }
}
