package io.github.sob1234509876.oc.engine.api.gt.production;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemStack;
import lombok.NonNull;

/**
 * One training recipe: the mirror of an item {@link OcEngineApiRecipe} whose output is a unit
 * instead of goods. The inputs are per batch item stacks the factory owner pays once when the
 * training becomes affordable; the unit is the entity type materialised next to the factory on
 * completion. Content registers entity recipes under their name so TRAIN commands resolve them.
 */
public interface OcEngineApiEntityRecipe extends OcEngineApiTypeAncestor {

    /** The factory types that may execute this recipe (observability only; the engine does not enforce it). */
    @NonNull
    OccObservableList<@NonNull OcEngineApiFactory> getRecipeUsers();

    /** The goods one training consumes, amounts per batch; empty means free training. */
    @NonNull
    OccObservableList<@NonNull OcEngineApiItemStack> getInput();

    /** The entity type materialised on completion. */
    @NonNull
    OcEngineApiEntity getUnit();

}
