package io.github.sob1234509876.oc.engine.api;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.net.URL;
import java.util.Optional;

public interface OcEngineApiTile extends OcEngineApiTypeAncestor {

    /**
     * The tile's texture URL. Empty by default: tiles carry no texture until content assigns a real
     * asset, and the flat color path goes through {@link #getRender()} instead.
     */
    @NonNull
    Optional<@Nullable URL> getTexture();

    /**
     * The render that turns one world tile into a render instruction for the client pipeline. Tile
     * rendering is type level: the returned instruction carries no coordinates and is identical for
     * every tile of the type — the client places it per cell from the tile placement (indices).
     */
    @NonNull
    OcEngineApiRender getRender();

    @NonNull
    OccObservableList<@NonNull OcEngineApiTileTag> getTags();
}
