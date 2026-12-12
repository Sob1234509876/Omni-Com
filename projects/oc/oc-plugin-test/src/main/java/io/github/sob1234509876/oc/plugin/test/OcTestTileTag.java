package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.api.OcEngineApiTileTag;
import lombok.Data;
import lombok.NonNull;

import java.net.URL;

// The plugin's implementation of OcEngineApiTileTag: the engine API declares the tile tag
// contract but ships no concrete type (unlike item and entity tags), so content that wants
// tile surface semantics has to bring its own. Same shape as the engine's OcEngineItemTag:
// a @Data value carrier matched by getName() in the engine systems.
@Data
public class OcTestTileTag implements OcEngineApiTileTag {

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private final long creationTime;

    @NonNull
    private URL icon;
}
