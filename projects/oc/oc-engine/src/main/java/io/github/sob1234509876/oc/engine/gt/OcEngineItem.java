package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiItemTag;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiItem;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import lombok.Data;
import lombok.NonNull;

import java.net.URL;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.OcEngineApiItem}: the type half
 * of the item/item-stack pair (the API names the type {@code Item} and the instance
 * {@code ItemStack}). Matching across type instances is done by {@code getName()} in the engine
 * systems, so two independently built items of the same name match.
 */
@Data
public class OcEngineItem implements OcEngineApiItem {

    @NonNull
    private String name;

    @NonNull
    private String description;

    private final long creationTime;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiItemTag> tags = Occ.list();

    @NonNull
    private URL icon;

}
