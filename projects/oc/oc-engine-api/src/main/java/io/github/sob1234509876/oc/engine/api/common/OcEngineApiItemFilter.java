package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemTag;
import lombok.NonNull;

/**
 * Shared mixin for every holder that filters items by tag lists — shared by
 * {@code OcEngineApiInventory} and {@code OcEngineApiLogisticInstruction} (different
 * packages, but the identical white/black list contract over {@code OcEngineApiItemTag}).
 */
public interface OcEngineApiItemFilter {

    /** Item tags accepted by the holder; empty admits everything not blacklisted. */
    @NonNull
    OccObservableList<@NonNull OcEngineApiItemTag> getItemWhiteList();

    /** Item tags rejected by the holder; wins over the white list. */
    @NonNull
    OccObservableList<@NonNull OcEngineApiItemTag> getItemBlackList();

}
