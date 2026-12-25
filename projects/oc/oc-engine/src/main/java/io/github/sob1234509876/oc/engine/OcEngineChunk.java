package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTile;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTileInstance;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import io.github.sob1234509876.oc.engine.api.gt.logistic.OcEngineApiPipeInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;

import java.util.concurrent.atomic.AtomicLong;

// Implementation of OcEngineApiChunk: a 64 by 64 tile square of one dimension. Every cell always
// holds one live OcEngineTileInstance; setTile replaces the cell's instance with a fresh one of the
// given tile type instead of mutating it, so ids name one tile generation. Buildings stand on the
// instances (placeBuilding, removeBuilding) — the chunk keeps no building list of its own;
// everything that needs "the buildings of this chunk" walks the tile grid
// (OcEngineChunkAccess#buildingsIn). The entities and pipes lists stay observable collections,
// which is what the server's websocket push and the persistence dirty tracking subscribe to.
@Data
public class OcEngineChunk implements OcEngineApiChunk {

    private final long creationDate;

    private final long x;

    private final long y;

    // The dimension that loaded this chunk, set by OcEngineDimension itself; the back reference
    // lets systems resolve a chunk's world without searching every dimension (the chunk coordinate
    // ambiguity of chunk (0,0), which every dimension keeps loaded).
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @NonNull
    private OcEngineDimension dimension;

    // Live tile instances, indexed [tileX][tileY], exactly 64 by 64.
    @ToString.Exclude
    @NonNull
    private OcEngineApiTileInstance[][] tileInstances;

    // Mints the tile instance ids (t1, t2, ...) of this chunk.
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private final transient AtomicLong tileIds = new AtomicLong();

    // Engine internal LRU stamp: the last tick this chunk was loaded, hit by a chunk loading
    // system load, or refreshed for holding live entities. Written only on the engine thread
    // (single writer), so no synchronisation rides along; the chunk loading system orders its
    // evictions by it. Bookkeeping, not world state — excluded from equality and the string form.
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private long lastAccessTick;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiEntityInstance> entities = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiPipeInstance> pipes = Occ.list();

    // Creates a chunk whose every cell holds a fresh OcEngineTileInstance of fillTile.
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
        // A standing building occupies every tile of its footprint (placeBuilding): swapping
        // one of them lifts the WHOLE building first, otherwise its other cells would keep a
        // reference nothing enumerates any more — a body invisible to every grid walk that
        // still blocked movement and footprint checks for good.
        if (tileInstances[tileX][tileY].getBuilding().orElse(null)
                instanceof OcEngineBuildingInstance standing) {
            removeBuilding(standing);
        }
        tileInstances[tileX][tileY] = newTileInstance(tile);
    }

    // Mints the next tile instance of this chunk: id t<n>, type tile.
    @NonNull
    private OcEngineTileInstance newTileInstance(@NonNull OcEngineApiTile tile) {
        return new OcEngineTileInstance("t" + tileIds.incrementAndGet(), tile);
    }

    // Engine internal build flow entry: stands a building on its footprint — every tile of the
    // width by height rectangle anchored at the building's current getLocation() cell, across
    // the chunk borders a footprint may straddle — and registers the anchor tile's chunk as the
    // back-reference (the one chunk that enumerates the building, see
    // OcEngineChunkAccess#buildingsIn). The anchor must lie inside this chunk. Occupying the
    // whole footprint is what makes a multi tile body solid: movement (a footprint tile is
    // impassable), the build orders' occupancy gate and the unit push-out all read it.
    // Replacing a footprint tile through setTile afterwards unstands the building.
    public void placeBuilding(@NonNull OcEngineBuildingInstance building) {
        forEachFootprintTile(building, (tileX, tileY, chunk) ->
                ((OcEngineTileInstance) chunk.tileInstances[tileX][tileY]).setBuilding(building));

        OcEngineTileInstance anchor =
                (OcEngineTileInstance) tileInstances[localX(building)][localY(building)];
        anchor.setBuilding(building);
        building.setChunk(this);
    }

    // Engine internal removal entry: lifts the building off every tile of its footprint and
    // clears the chunk back-reference. A no-op registration wise when no footprint tile points
    // at the building any more.
    public void removeBuilding(@NonNull OcEngineBuildingInstance building) {
        forEachFootprintTile(building, (tileX, tileY, chunk) -> {
            if (chunk.tileInstances[tileX][tileY].getBuilding().orElse(null) == building) {
                ((OcEngineTileInstance) chunk.tileInstances[tileX][tileY]).setBuilding(null);
            }
        });
        building.setChunk(null);
    }

    // Runs the visitor on every tile of the building's footprint with the chunk that owns the
    // tile. A location without a resolvable engine dimension (a foreign OcEngineApiLocation) has
    // no world to resolve neighbours from: the footprint collapses to the anchor cell here.
    private void forEachFootprintTile(@NonNull OcEngineBuildingInstance building,
            @NonNull FootprintTileVisitor visitor) {
        long anchorX = building.getLocation().getX();
        long anchorY = building.getLocation().getY();
        long width = building.getType().getWidth();
        long height = building.getType().getHeight();
        var dimension = building.getLocation().getDimension();

        for (long tileY = anchorY; tileY < anchorY + height; tileY++) {
            for (long tileX = anchorX; tileX < anchorX + width; tileX++) {
                int localTileX = Math.floorMod(tileX, DEFAULT_WIDTH);
                int localTileY = Math.floorMod(tileY, DEFAULT_HEIGHT);
                OcEngineChunk chunk = dimension instanceof OcEngineDimension engineDimension
                        ? engineDimension.loadChunk(Math.floorDiv(tileX, DEFAULT_WIDTH),
                                Math.floorDiv(tileY, DEFAULT_HEIGHT))
                        : this;
                visitor.visit(localTileX, localTileY, chunk);
            }
        }
    }

    @FunctionalInterface
    private interface FootprintTileVisitor {

        void visit(int tileX, int tileY, @NonNull OcEngineChunk chunk);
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
