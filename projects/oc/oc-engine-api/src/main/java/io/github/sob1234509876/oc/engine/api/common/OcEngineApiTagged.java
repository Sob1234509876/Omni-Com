package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import lombok.NonNull;

/**
 * Shared mixin for every type classified by tags — shared by
 * {@code OcEngineApiEntity} (by {@code OcEngineApiEntityTag}), {@code OcEngineApiItem}
 * (by {@code OcEngineApiItemTag}) and {@code OcEngineApiTile} (by {@code OcEngineApiTileTag}).
 *
 * @param <T> the tag family classifying this type
 */
public interface OcEngineApiTagged<T extends OcEngineApiTypeAncestor> {

    /** The tags attached to the type; the list is observable. */
    @NonNull
    OccObservableList<@NonNull T> getTags();

}
