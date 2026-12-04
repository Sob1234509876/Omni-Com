package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEnginePreciseLocation;
import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.OcEngineApiPreciseLocation;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBulletInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrierInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortalInstance;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilderInstance;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurretInstance;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance}: the
 * live half of the entity pair. The position is a {@link OcEnginePreciseLocation} (dimension plus
 * double tile coordinates); writing it re-buckets the entity across chunk borders and dimensions,
 * so engine internals never hand-move an entity between worlds. Rotation is the 0..1 turn fraction
 * the API standardises on. The engine keeps the chunk back-reference so systems can move an entity
 * between chunks and spawn bullets into the right list; it and the target state are excluded from
 * {@code equals}/{@code hashCode} to break the entity-chunk and entity-entity cycles.
 */
@Data
public class OcEngineEntityInstance
        implements OcEngineApiEntityInstance {

    @NonNull
    private final String id;

    @NonNull
    private final OcEngineEntity type;

    /**
     * The live position; assigned when the instance is spawned or moved. {@code null} only while
     * the instance has never entered a world (instantiated but not spawned yet).
     */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Nullable
    private OcEngineApiPreciseLocation location;

    private double rotation;

    @NonNull
    private NaturalNumber health;

    @NonNull
    private NaturalNumber shield;

    /** The entity this one fights; set by attack orders, read first by turret acquisition. */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @NonNull
    private Optional<@NonNull OcEngineApiEntityInstance> target = Optional.empty();

    /** The tile the entity walks to; armed by move orders, drained by the movement system. */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @NonNull
    private Optional<@NonNull OcEngineApiLocation> movementTarget = Optional.empty();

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

    /**
     * Writes the position and re-buckets the entity: a step inside the chunk is a pure field
     * write, a step across a chunk border (or a dimension change, the portal case) moves the
     * entity into the destination chunk of the location's dimension, loading it on demand.
     */
    @Override
    public void setLocation(@NonNull OcEngineApiPreciseLocation location) {
        OcEngineApiPreciseLocation previous = this.location;
        this.location = location;
        OcEngineChunk current = this.chunk;
        if (current == null) {
            return;
        }
        long chunkX = OcEngineChunkAccess.chunkOf(location.getX());
        long chunkY = OcEngineChunkAccess.chunkOf(location.getY());
        boolean sameWorld = previous != null && previous.getDimension() == location.getDimension();
        if (sameWorld && current.getX() == chunkX && current.getY() == chunkY) {
            return;
        }
        current.getEntities().remove(this);
        OcEngineChunk target = ((OcEngineDimension) location.getDimension())
                .loadChunk(chunkX, chunkY);
        target.getEntities().add(this);
        this.chunk = target;
    }

    /** Arms or clears the fight target; {@code null} clears it. */
    @Override
    public void setTarget(@Nullable OcEngineApiEntityInstance target) {
        this.target = Optional.ofNullable(target);
    }

    /** Arms or clears the walk order; {@code null} clears it. */
    @Override
    public void setMovementTarget(@Nullable OcEngineApiLocation movementTarget) {
        this.movementTarget = Optional.ofNullable(movementTarget);
    }
}
