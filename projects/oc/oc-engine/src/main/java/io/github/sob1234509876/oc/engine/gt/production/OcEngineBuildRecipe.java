package io.github.sob1234509876.oc.engine.gt.production;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemStack;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilder;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortal;
import lombok.Data;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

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

    // Portal-site marker: when true the build's completion spawns the portal type below at the
    // footprint centre instead of promoting the site body (a gate is a portal instance, not a
    // building). Additive engine state on the recipe — the alternative was a name-key sniff.
    private boolean portalSite;

    // The portal type a portal-site build spawns; null unless portalSite.
    @Nullable
    private OcEnginePortal portalType;
}
