package io.github.sob1234509876.oc.engine.gt.production;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiItemStack;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactory;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe}:
 * one crafting recipe. Input and output are item stacks whose amounts are per batch; matching
 * against inventory contents is by item name.
 */
@Data
public class OcEngineRecipe
        implements OcEngineApiRecipe {

    @NonNull
    private String name;

    @NonNull
    private String description;

    private final long creationTime;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiFactory> recipeUsers = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiItemStack> input = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiItemStack> output = Occ.list();

}
