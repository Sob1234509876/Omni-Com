package io.github.sob1234509876.oc.engine.gt.production;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemStack;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilder;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import lombok.Data;
import lombok.NonNull;

// Implementation of OcEngineApiBuildRecipe: a recipe that constructs a building. Input stacks are
// consumed from the build order's input inventory; the output building type is instantiated into
// the chunk on completion.
@Data
public class OcEngineBuildRecipe
        implements OcEngineApiBuildRecipe {

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private final long creationTime;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiBuilder> recipeUsers = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiItemStack> input = Occ.list();

    @NonNull
    private OcEngineBuilding output;
}
