package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import lombok.Getter;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Uniform grid broad phase. Ported from the old {@code oc-rts-engine} {@code GridSpatialIndex}:
 * entities are bucketed into square cells of a few tiles, which keeps the cost of a "give me
 * everything within two tiles" query proportional to the neighbourhood size instead of the number of
 * units on the map. The engine rebuilds one index per dimension each tick in the chunk loading
 * phase, so this class only implements the query side plus insert/update/remove for callers that
 * keep an index alive longer.
 */
public final class OcEngineGridSpatialIndex {

    @Getter
    private final double cellSize;

    private final Map<Long, List<OcEngineEntityInstance>> cells = new HashMap<>();

    private final Map<OcEngineEntityInstance, long[]> entityCells = new IdentityHashMap<>();

    @Getter
    private int size;

    public OcEngineGridSpatialIndex(double cellSize) {
        if (cellSize <= 0d) {
            throw new IllegalArgumentException("cell size must be positive, was " + cellSize);
        }
        this.cellSize = cellSize;
    }

    public void insert(@NonNull OcEngineEntityInstance entity) {
        long[] entityCellList = cellsOf(entity);
        entityCells.put(entity, entityCellList);
        for (long cell : entityCellList) {
            cells.computeIfAbsent(cell, key -> new ArrayList<>()).add(entity);
        }
        size++;
    }

    public void remove(@NonNull OcEngineEntityInstance entity) {
        long[] entityCellList = entityCells.remove(entity);
        if (entityCellList == null) {
            return;
        }
        for (long cell : entityCellList) {
            List<OcEngineEntityInstance> bucket = cells.get(cell);
            if (bucket != null) {
                bucket.remove(entity);
                if (bucket.isEmpty()) {
                    cells.remove(cell);
                }
            }
        }
        size--;
    }

    public void update(@NonNull OcEngineEntityInstance entity) {
        long[] current = entityCells.get(entity);
        if (current == null) {
            insert(entity);
            return;
        }
        long[] updated = cellsOf(entity);
        if (Arrays.equals(updated, current)) {
            return;
        }
        for (long cell : current) {
            List<OcEngineEntityInstance> bucket = cells.get(cell);
            if (bucket != null) {
                bucket.remove(entity);
                if (bucket.isEmpty()) {
                    cells.remove(cell);
                }
            }
        }
        for (long cell : updated) {
            cells.computeIfAbsent(cell, key -> new ArrayList<>()).add(entity);
        }
        entityCells.put(entity, updated);
    }

    /**
     * Every entity instance whose centre lies within {@code radius} of the centre point, in bucket
     * encounter order; ties and orderings are stable for a given insertion history.
     */
    @NonNull
    public List<@NonNull OcEngineEntityInstance> inRadius(double centerX, double centerY, double radius) {
        List<OcEngineEntityInstance> found = new ArrayList<>();
        Map<OcEngineEntityInstance, Boolean> seen = new IdentityHashMap<>();
        double radiusSquared = radius * radius;
        int minCellX = cellIndex(centerX - radius);
        int maxCellX = cellIndex(centerX + radius);
        int minCellY = cellIndex(centerY - radius);
        int maxCellY = cellIndex(centerY + radius);
        for (int cellY = minCellY; cellY <= maxCellY; cellY++) {
            for (int cellX = minCellX; cellX <= maxCellX; cellX++) {
                List<OcEngineEntityInstance> bucket = cells.get(cellKey(cellX, cellY));
                if (bucket == null) {
                    continue;
                }
                for (OcEngineEntityInstance entity : bucket) {
                    if (seen.put(entity, Boolean.TRUE) != null) {
                        continue;
                    }
                    double dx = xOf(entity) - centerX;
                    double dy = yOf(entity) - centerY;
                    if (dx * dx + dy * dy <= radiusSquared) {
                        found.add(entity);
                    }
                }
            }
        }
        return found;
    }

    /**
     * The nearest entity passing the filter within the radius, or {@code null}; ties are broken by
     * insertion order, which is deterministic for a rebuilt-per-tick index.
     */
    public OcEngineEntityInstance nearest(double centerX, double centerY, double radius,
            @NonNull Predicate<OcEngineEntityInstance> filter) {
        OcEngineEntityInstance best = null;
        double bestDistance = Double.MAX_VALUE;
        for (OcEngineEntityInstance entity : inRadius(centerX, centerY, radius)) {
            if (!filter.test(entity)) {
                continue;
            }
            double dx = xOf(entity) - centerX;
            double dy = yOf(entity) - centerY;
            double distance = dx * dx + dy * dy;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = entity;
            }
        }
        return best;
    }

    public void clear() {
        cells.clear();
        entityCells.clear();
        size = 0;
    }

    /** Number of non empty cells, for debugging and tests. */
    public int occupiedCellCount() {
        return cells.size();
    }

    /** Every cell an entity can be found in; multi-tile footprints are not modelled, centres only. */
    private long[] cellsOf(@NonNull OcEngineEntityInstance entity) {
        int cellX = cellIndex(xOf(entity));
        int cellY = cellIndex(yOf(entity));
        return new long[]{cellKey(cellX, cellY)};
    }

    /** The entity's x, or origin while it has never been placed (null location). */
    private static double xOf(@NonNull OcEngineEntityInstance entity) {
        return entity.getLocation() == null ? 0d : entity.getLocation().getX();
    }

    /** The entity's y, or origin while it has never been placed (null location). */
    private static double yOf(@Nullable OcEngineEntityInstance entity) {
        return entity == null || entity.getLocation() == null ? 0d : entity.getLocation().getY();
    }

    private int cellIndex(double coordinate) {
        return (int) Math.floor(coordinate / cellSize);
    }

    private static long cellKey(int cellX, int cellY) {
        return ((long) cellX << 32) ^ (cellY & 0xFFFFFFFFL);
    }
}
