package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTile;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuildingInstance;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import io.github.sob1234509876.oc.engine.api.gt.logistic.OcEngineApiPipeInstance;
import lombok.Data;
import lombok.NonNull;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.OcEngineApiChunk}: a 64 by 64 tile
 * square of one dimension that directly holds the instance objects standing on it. The three
 * component lists are observable collections, which is what the server's websocket push and the
 * persistence dirty tracking subscribe to.
 */
@Data
public class OcEngineChunk implements OcEngineApiChunk {

    private final long creationDate;

    private final long x;

    private final long y;

    /** Tile grid in row major order, exactly {@value #DEFAULT_WIDTH} by {@value #DEFAULT_HEIGHT}. */
    @NonNull
    private OcEngineApiTile[] tiles;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiBuildingInstance> buildings = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiEntityInstance> entities = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiPipeInstance> pipes = Occ.list();

    /**
     * Creates a chunk whose every tile is {@code fillTile}.
     */
    public OcEngineChunk(long x, long y, long creationDate, @NonNull OcEngineApiTile fillTile) {
        this.x = x;
        this.y = y;
        this.creationDate = creationDate;
        this.tiles = new OcEngineApiTile[DEFAULT_WIDTH * DEFAULT_HEIGHT];
        java.util.Arrays.fill(this.tiles, fillTile);
    }

    @Override
    public @NonNull OcEngineApiTile getTile(int tileX, int tileY) {
        requireInside(tileX, tileY);
        return tiles[tileY * DEFAULT_WIDTH + tileX];
    }

    @Override
    public void setTile(int tileX, int tileY, @NonNull OcEngineApiTile tile) {
        requireInside(tileX, tileY);
        tiles[tileY * DEFAULT_WIDTH + tileX] = tile;
    }

    private void requireInside(int tileX, int tileY) {
        if (tileX < 0 || tileX >= DEFAULT_WIDTH || tileY < 0 || tileY >= DEFAULT_HEIGHT) {
            throw new IndexOutOfBoundsException("tile (" + tileX + ", " + tileY + ") is outside the "
                + DEFAULT_WIDTH + "x" + DEFAULT_HEIGHT + " chunk");
        }
    }
}
