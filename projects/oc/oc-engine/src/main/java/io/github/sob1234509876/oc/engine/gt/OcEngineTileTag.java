package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.engine.api.OcEngineApiTileTag;
import lombok.Data;
import lombok.NonNull;

import java.net.URL;

// Implementation of OcEngineApiTileTag: the tag vocabulary of tiles. The engine systems match
// tags by getName(), so content may rebuild tag objects independently as long as the names
// agree.
@Data
public class OcEngineTileTag implements OcEngineApiTileTag {

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private final long creationTime;

    @NonNull
    private URL icon;

}
