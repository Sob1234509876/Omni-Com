package io.github.sob1234509876.oc.engine.gt.production;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemStack;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiEntityRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactory;
import lombok.Data;
import lombok.NonNull;

/**
 * Implementation of {@link OcEngineApiEntityRecipe}: one training recipe — the mirror of
 * {@link OcEngineRecipe} whose output is a unit. Input amounts are per batch; matching against
 * inventory contents is by item name, exactly like item production.
 */
@Data
public class OcEngineEntityRecipe
        implements OcEngineApiEntityRecipe {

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
    private OcEngineApiEntity unit;

}
