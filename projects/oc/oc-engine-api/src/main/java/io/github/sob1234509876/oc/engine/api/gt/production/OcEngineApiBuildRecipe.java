package io.github.sob1234509876.oc.engine.api.gt.production;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemStack;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortal;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortalInstance;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

public interface OcEngineApiBuildRecipe extends OcEngineApiTypeAncestor {


    // Portal-site marker: when true the build's completion spawns the portal type below at the
    // footprint centre instead of promoting the site body (a gate is a portal instance, not a
    // building). Additive engine state on the recipe — the alternative was a name-key sniff.
    boolean isPortalSite();

    // The portal type a portal-site build spawns; null unless isPortalSite.
    @Nullable
    OcEngineApiPortal getPortalType();
    @NonNull
    OccObservableList<@NonNull OcEngineApiBuilder> getRecipeUsers();

    @NonNull
    OccObservableList<@NonNull OcEngineApiItemStack> getInput();

    @NonNull
    OcEngineApiBuilding getOutput();

}
