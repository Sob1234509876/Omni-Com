package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBulletInstance;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiCarrierInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiPortalInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilderInstance;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurretInstance;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactoryInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurretInstance;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;
import org.jetbrains.annotations.Nullable;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance}: the
 * live half of the entity pair. Positions are doubles (tile units), rotation is the 0..1 turn
 * fraction the API standardises on. The engine keeps the chunk back-reference so systems can move an
 * entity between chunks and spawn bullets into the right list; it is excluded from
 * {@code equals}/{@code hashCode} to break the entity-chunk cycle.
 */
@Data
public class OcEngineEntityInstance
        implements OcEngineApiEntityInstance {

    @NonNull
    private final String id;

    @NonNull
    private final OcEngineEntity type;

    private double x;

    private double y;

    private double rotation;

    @NonNull
    private NaturalNumber health;

    @NonNull
    private NaturalNumber shield;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiFactoryInstance> factories = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiCarrierInstance> carriers = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiInventoryInstance> inventories = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiPortalInstance> portals = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiBuilderInstance> builders = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiTurretInstance> turrets = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineAntiBulletInstance> antiBullet = Occ.list();

    /** The chunk the entity currently stands in; excluded from value identity to break the cycle. */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Nullable
    private OcEngineChunk chunk;

    /**
     * Creates an instance without the type deep copy; prefer the factory in the root package, which
     * fills health, shield and every component list from the type.
     */
    public OcEngineEntityInstance(@NonNull String id, @NonNull OcEngineEntity type,
            @NonNull NaturalNumber health, @NonNull NaturalNumber shield) {
        this.id = id;
        this.type = type;
        this.health = health;
        this.shield = shield;
    }
}
