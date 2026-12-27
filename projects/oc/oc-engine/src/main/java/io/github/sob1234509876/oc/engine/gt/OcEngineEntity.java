package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTileTag;
import io.github.sob1234509876.oc.engine.api.gt.EntityType;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiAction;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityTag;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrier;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventory;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortal;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilder;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactory;
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiTeam;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBullet;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.gt.team.OcEngineTeams;
import io.github.sob1234509876.oc.engine.render.OcEngineEntityRender;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.net.URL;

// Implementation of OcEngineApiEntity: the type half of the entity pair. Every component list is
// an observable collection and every numeric default is a sane value (one health, zero speed) so
// a freshly built type is always valid before content fills in the real numbers.
@Data
public class OcEngineEntity implements OcEngineApiEntity {

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private final long creationTime;

    @Nullable
    private URL texture = null;

    @NonNull
    private OcEngineApiRender render = OcEngineEntityRender.getInstance();

    @NonNull
    private EntityType entityType = EntityType.PASSIVE;

    private double mass = 1d;

    private double radius = 0.3d;

    // The unit's collision volume; carrier hold space reads crewSize below (the two are
    // separate: size is the body's collision footprint, crewSize its crew-slot weight).
    @NonNull
    private OcGggIntegerNumber size = OcEngineAmounts.ONE;

    // The space one instance takes inside a carrier's hold (crew slots): the board capacity
    // check and the debark release both compare this weight with the carrier's maxSize. Content
    // sets tank 50, soldier 5 and base truck 1000 (so a 100-slot truck bed never holds a truck);
    // the default one slot keeps every unconfigured type boardable.
    @NonNull
    private OcGggIntegerNumber crewSize = OcEngineAmounts.ONE;

    private double accelerationSpeed = 1d;

    private double decelerationSpeed = 1d;

    private double maxSpeed = 1d;

    // Turning rate in circles per tick (1.0 = a full 360 degree turn in one tick): the default
    // makes any turn of up to one circle complete inside the tick (the historical snap), a
    // smaller value turns the facing over time via OcEngineMovementSystem.rotateToward.
    private double rotationSpeed = 1d;

    @NonNull
    private OcGggIntegerNumber maxHealth = OcEngineAmounts.ONE;

    @NonNull
    private OcGggIntegerNumber healthRegenerationRate = OcEngineAmounts.ZERO;

    @NonNull
    private OcGggIntegerNumber maxShield = OcEngineAmounts.ZERO;

    @NonNull
    private OcGggIntegerNumber shieldRegenerationRate = OcEngineAmounts.ZERO;

    // Combat immunity flag behind the API's isInvulnerable(): the combat system's damage gate
    // refuses every normal damage source (bullets, splash, the building assault) against an
    // invulnerable type. Hand-written accessor below so the @Override stays visible.
    private boolean invulnerable;

    // The entity type's team; defaults to OcEngineTeams#NEUTRAL so an unconfigured world is
    // peaceful, content overrides it (and instances inherit the value through their type).
    @NonNull
    private OcEngineApiTeam team = OcEngineTeams.NEUTRAL;

    // The skills clients can call on the type's instances; empty until content mounts actions.
    @NonNull
    private OccObservableList<@NonNull OcEngineApiAction> actions = Occ.list();

    // The tile tags the type may stand on; empty means "any tile" at the system level.
    @NonNull
    private OccObservableList<@NonNull OcEngineApiTileTag> tilesCanBeOn = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiFactory> factories = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiCarrier> carriers = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiInventory> inventories = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiPortal> portals = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiBuilder> builders = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiTurret> turrets = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineAntiBullet> antiBullet = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiEntityTag> tags = Occ.list();

    // Hand-written so the flag carries @Override: Lombok skips the getter when a same-named
    // method exists.
    @Override
    public boolean isInvulnerable() {
        return invulnerable;
    }

}
