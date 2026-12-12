package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemTag;
import lombok.Data;
import lombok.NonNull;

import java.net.URL;

// Implementation of OcEngineApiItem: the type half of the item/item-stack pair (the API names the
// type Item and the instance ItemStack). Matching across type instances is done by getName() in
// the engine systems, so two independently built items of the same name match.
@Data
public class OcEngineItem implements OcEngineApiItem {

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private final long creationTime;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiItemTag> tags = Occ.list();

    @NonNull
    private URL icon;

}
