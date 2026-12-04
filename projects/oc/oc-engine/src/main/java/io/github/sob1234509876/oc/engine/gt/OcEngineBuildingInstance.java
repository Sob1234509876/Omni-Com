package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuildingInstance;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiTeam;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBulletInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrierInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortalInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilderInstance;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurretInstance;
import io.github.sob1234509876.oc.engine.gt.team.OcEngineTeams;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuildingInstance}:
 * the live half of the building pair. Building coordinates are long tile positions of the anchor
 * (top left) corner inside one dimension; the build flow places the instance onto the chunk's tile
 * grid ({@code OcEngineChunk#placeBuilding}). The team starts neutral and content overrides it; the
 * chunk back-reference and the fight target are excluded from value identity.
 */
@Data
public class OcEngineBuildingInstance
        implements OcEngineApiBuildingInstance {

    @NonNull
    private final String id;

    @NonNull
    private final OcEngineBuilding type;

    /**
     * The anchor tile position; assigned by the build flow. {@code null} only while the instance
     * has never been placed.
     */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Nullable
    private OcEngineApiLocation location;

    @NonNull
    private NaturalNumber health;

    @NonNull
    private NaturalNumber shield;

    /** Defaults to {@link OcEngineTeams#NEUTRAL}; content overrides after instantiation. */
    @NonNull
    private OcEngineApiTeam team = OcEngineTeams.NEUTRAL;

    /** The entity this building fights; set by attack orders, read first by turret acquisition. */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @NonNull
    private Optional<@NonNull OcEngineApiEntityInstance> target = Optional.empty();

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

    /** The chunk the building stands in; excluded from value identity to break the cycle. */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Nullable
    private OcEngineChunk chunk;

    /**
     * Creates an instance without the type deep copy; prefer the factory in the root package, which
     * fills health, shield and every component list from the type.
     */
    public OcEngineBuildingInstance(@NonNull String id, @NonNull OcEngineBuilding type,
            @NonNull NaturalNumber health, @NonNull NaturalNumber shield) {
        this.id = id;
        this.type = type;
        this.health = health;
        this.shield = shield;
    }

    /** Arms or clears the fight target; {@code null} clears it. */
    @Override
    public void setTarget(@Nullable OcEngineApiEntityInstance target) {
        this.target = Optional.ofNullable(target);
    }
}
