package io.github.sob1234509876.oc.engine.api;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import io.github.sob1234509876.oc.engine.api.gt.logistic.OcEngineApiPipeInstance;
import lombok.NonNull;

public interface OcEngineApiChunk {

    long getCreationDate();

    long getX();

    long getY();

    int DEFAULT_WIDTH = 64;
    int DEFAULT_HEIGHT = 64;

    /**
     * The live tile instance at the cell. A chunk owns a {@code width × height} grid of instances;
     * every cell always holds one — assigning a tile type through {@link #setTile} replaces the
     * instance with a fresh one of that type. Buildings stand on the instance
     * ({@link OcEngineApiTileInstance#getBuilding()}), not in a chunk-wide list.
     */
    @NonNull
    OcEngineApiTileInstance getTileInstance(int x, int y);

    /**
     * Replaces the tile instance at the cell with a fresh instance of the given tile type. The
     * type is the class; the chunk instantiates it per cell.
     */
    void setTile(int x, int y, @NonNull OcEngineApiTile tile);

    @NonNull
    OccObservableList<@NonNull OcEngineApiEntityInstance> getEntities();

    @NonNull
    OccObservableList<@NonNull OcEngineApiPipeInstance> getPipes();

}
