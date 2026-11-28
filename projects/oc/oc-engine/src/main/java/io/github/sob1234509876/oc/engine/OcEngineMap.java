package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.OcEngineApiDimension;
import io.github.sob1234509876.oc.engine.api.OcEngineApiMap;
import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import lombok.Data;
import lombok.NonNull;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.OcEngineApiMap}: a named group of
 * dimensions. The dimension list is an observable collection so the server sees dimension changes
 * the same way it sees chunk and entity changes.
 */
@Data
public class OcEngineMap implements OcEngineApiMap {

    @NonNull
    private String name;

    @NonNull
    private String description;

    private final long creationTime;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiDimension> dimensions = Occ.list();

}
