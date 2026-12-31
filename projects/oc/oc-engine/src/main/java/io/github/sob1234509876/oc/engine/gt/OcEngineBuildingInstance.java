package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuildingInstance;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrierInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortalInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilderInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiTeam;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBulletInstance;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurretInstance;
import io.github.sob1234509876.oc.engine.gt.team.OcEngineTeams;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.ToString;
import org.jetbrains.annotations.Nullable;

// Implementation of OcEngineApiBuildingInstance: the live half of the building pair. Building
// coordinates are long tile positions of the anchor (top left) corner inside one dimension; the
// build flow places the instance onto the chunk's tile grid (placeBuilding). The team is copied
// from the type by the instantiate factory (content sets it on the type); the chunk back-reference
// and the fight target are excluded from value identity.
//
// The generated constructor takes only the identity fields without the type deep copy; prefer the
// factory in the root package, which fills health, shield and every component list from the type.
@Data
@RequiredArgsConstructor
public class OcEngineBuildingInstance
        implements OcEngineApiBuildingInstance {

    @NonNull
    private final String id;

    @NonNull
    private final OcEngineBuilding type;

    // The anchor tile position; assigned by the build flow. Null only while the instance has
    // never been placed.
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Nullable
    private OcEngineApiLocation location;

    @NonNull
    private OcGggIntegerNumber health;

    @NonNull
    private OcGggIntegerNumber shield;

    // Inherited from the type through the instantiate factory; defaults to OcEngineTeams#NEUTRAL
    // until the type sets its faction.
    @NonNull
    private OcEngineApiTeam team = OcEngineTeams.NEUTRAL;

    // The entity this building fights; set by attack orders, read first by turret acquisition.
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Nullable
    private OcEngineApiEntityInstance target;

    // Under-construction site body: true from the build order's start-of-work instantiation
    // until the order completes. A site body cannot be operated (production/transfer/load
    // gates refuse it), does not regenerate (only destruction removes it) and renders
    // translucent on the client. Engine state, not identity — excluded from equals/hashCode
    // (mutable-key lesson: chunks sit in hash-keyed bookkeeping sets).
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private boolean isBuilding;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiFactoryInstance> factories = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiPortalInstance> portals = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiInventoryInstance> inventories = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiCarrierInstance> carriers = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiTurretInstance> turrets = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiBuilderInstance> builders = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineAntiBulletInstance> antiBullet = Occ.list();

    // The chunk the building stands in; excluded from value identity to break the cycle.
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Nullable
    private OcEngineChunk chunk;

    // Arms or clears the fight target; null clears it.
    @Override
    public void setTarget(@Nullable OcEngineApiEntityInstance target) {
        this.target = target;
    }
}
