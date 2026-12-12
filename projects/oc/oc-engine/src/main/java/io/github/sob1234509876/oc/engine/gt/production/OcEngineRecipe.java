package io.github.sob1234509876.oc.engine.gt.production;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemStack;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactory;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe;
import lombok.Data;
import lombok.NonNull;

// Implementation of OcEngineApiRecipe: one crafting recipe. Input and output are item stacks
// whose amounts are per batch; matching against inventory contents is by item name.
@Data
public class OcEngineRecipe
        implements OcEngineApiRecipe {

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private final long creationTime;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiFactory> recipeUsers = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiItemStack> input = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiItemStack> output = Occ.list();

}
