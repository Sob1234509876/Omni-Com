package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTile;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTileInstance;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuildingInstance;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import io.github.sob1234509876.oc.engine.api.gt.logistic.OcEngineApiPipeInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Implementation of {@link OcEngineApiChunk}: a 64 by 64 tile square of one dimension. Every cell
 * always holds one live {@link OcEngineTileInstance}; {@link #setTile} replaces the cell's instance
 * with a fresh one of the given tile type instead of mutating it, so ids name one tile generation.
 * Buildings stand on the instances ({@link #placeBuilding}, {@link #removeBuilding}) — the chunk
 * keeps no building list of its own; everything that needs "the buildings of this chunk" walks the
 * tile grid ({@code OcEngineChunkAccess#buildingsIn}). The entities and pipes lists stay observable
 * collections, which is what the server's websocket push and the persistence dirty tracking
 * subscribe to.
 */
@Data
public class OcEngineChunk implements OcEngineApiChunk {

    private final long creationDate;

    private final long x;

    private final long y;

    /**
     * The dimension that loaded this chunk, set by {@code OcEngineDimension} itself; the back
     * reference lets systems resolve a chunk's world without searching every dimension (the chunk
     * coordinate ambiguity of chunk {@code (0,0)}, which every dimension keeps loaded).
     */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @NonNull
    private OcEngineDimension dimension;

    /** Live tile instances, indexed {@code [tileX][tileY]}, exactly 64 by 64. */
    @ToString.Exclude
    @NonNull
    private OcEngineApiTileInstance[][] tileInstances;

    /** Mints the tile instance ids ({@code t1}, {@code t2}, ...) of this chunk. */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private final transient AtomicLong tileIds = new AtomicLong();

    /**
     * Engine internal LRU stamp: the last tick this chunk was loaded, hit by a chunk loading system
     * load, or refreshed for holding live entities. Written only on the engine thread (single
     * writer), so no synchronisation rides along; the chunk loading system orders its evictions by
     * it. Bookkeeping, not world state — excluded from equality and the string form.
     */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private long lastAccessTick;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiEntityInstance> entities = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiPipeInstance> pipes = Occ.list();

    /**
     * Creates a chunk whose every cell holds a fresh {@link OcEngineTileInstance} of
     * {@code fillTile}.
     */
    public OcEngineChunk(long x, long y, long creationDate, @NonNull OcEngineApiTile fillTile) {
        this.x = x;
        this.y = y;
        this.creationDate = creationDate;
        this.tileInstances = new OcEngineApiTileInstance[DEFAULT_WIDTH][DEFAULT_HEIGHT];
        for (int tileY = 0; tileY < DEFAULT_HEIGHT; tileY++) {
            for (int tileX = 0; tileX < DEFAULT_WIDTH; tileX++) {
                this.tileInstances[tileX][tileY] = newTileInstance(fillTile);
            }
        }
    }

    @Override
    public @NonNull OcEngineApiTileInstance getTileInstance(int tileX, int tileY) {
        requireInside(tileX, tileY);
        return tileInstances[tileX][tileY];
    }

    @Override
    public void setTile(int tileX, int tileY, @NonNull OcEngineApiTile tile) {
        requireInside(tileX, tileY);
        tileInstances[tileX][tileY] = newTileInstance(tile);
    }

    /** Mints the next tile instance of this chunk: id {@code t<n>}, type {@code tile}. */
    @NonNull
    private OcEngineTileInstance newTileInstance(@NonNull OcEngineApiTile tile) {
        return new OcEngineTileInstance("t" + tileIds.incrementAndGet(), tile);
    }

    /**
     * Engine internal build flow entry: stands a finished building on its anchor tile (its current
     * {@code getLocation()} local cell) and registers the chunk back-reference. The production
     * system places the location before calling this; replacing a tile through {@link #setTile}
     * afterwards silently unstands the building, which engine content never does.
     */
    public void placeBuilding(@NonNull OcEngineBuildingInstance building) {
        OcEngineTileInstance anchor =
                (OcEngineTileInstance) tileInstances[localX(building)][localY(building)];
        anchor.setBuilding(building);
        building.setChunk(this);
    }

    /**
     * Engine internal removal entry: lifts the building off its anchor tile and clears the chunk
     * back-reference. A no-op registration wise when the anchor tile no longer points at the
     * building (its cell was replaced).
     */
    public void removeBuilding(@NonNull OcEngineBuildingInstance building) {
        OcEngineTileInstance anchor =
                (OcEngineTileInstance) tileInstances[localX(building)][localY(building)];
        if (anchor.getBuilding().orElse(null) == building) {
            anchor.setBuilding(null);
        }
        building.setChunk(null);
    }

    private int localX(@NonNull OcEngineBuildingInstance building) {
        return Math.floorMod(building.getLocation().getX(), DEFAULT_WIDTH);
    }

    private int localY(@NonNull OcEngineBuildingInstance building) {
        return Math.floorMod(building.getLocation().getY(), DEFAULT_HEIGHT);
    }

    private void requireInside(int tileX, int tileY) {
        if (tileX < 0 || tileX >= DEFAULT_WIDTH || tileY < 0 || tileY >= DEFAULT_HEIGHT) {
            throw new IndexOutOfBoundsException("tile (" + tileX + ", " + tileY + ") is outside the "
                + DEFAULT_WIDTH + "x" + DEFAULT_HEIGHT + " chunk");
        }
    }
}
