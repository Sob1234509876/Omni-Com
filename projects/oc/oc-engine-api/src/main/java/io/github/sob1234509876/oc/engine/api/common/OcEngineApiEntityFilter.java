package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityTag;
import lombok.NonNull;

/**
 * Shared mixin for every type that filters entities by tag lists — shared by
 * {@code OcEngineApiCarrier} and {@code OcEngineApiPortal}. The white list admits,
 * the black list rejects; the same semantics on both holders.
 */
public interface OcEngineApiEntityFilter {

    /** Entity tags accepted by the holder; empty admits everything not blacklisted. */
    @NonNull
    OccObservableList<@NonNull OcEngineApiEntityTag> getEntityWhiteList();

    /** Entity tags rejected by the holder; wins over the white list. */
    @NonNull
    OccObservableList<@NonNull OcEngineApiEntityTag> getEntityBlackList();

}
