package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTileTag;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiAction;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrier;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventory;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortal;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilder;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactory;
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiTeam;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBullet;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.render.OcEngineBuildingRender;
import io.github.sob1234509876.oc.engine.gt.team.OcEngineTeams;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.net.URL;

// Implementation of OcEngineApiBuilding: the type half of the building pair, including the
// footprint size a build order places on the grid.
@Data
public class OcEngineBuilding implements OcEngineApiBuilding {

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private final long creationTime;

    private int width = 1;

    private int height = 1;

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

    // The building type's team; defaults to OcEngineTeams#NEUTRAL so an unconfigured world is
    // peaceful, content overrides it (and instances inherit the value through their type).
    @NonNull
    private OcEngineApiTeam team = OcEngineTeams.NEUTRAL;

    @Nullable
    private URL texture = null;

    @NonNull
    private OcEngineApiRender render = OcEngineBuildingRender.getInstance();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiFactory> factories = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiPortal> portals = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiInventory> inventories = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiCarrier> carriers = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiTurret> turrets = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineApiBuilder> builders = Occ.list();

    @NonNull
    private OccObservableList<@NonNull OcEngineAntiBullet> antiBullet = Occ.list();

    // The skills clients can call on the type's instances; empty until content mounts actions.
    @NonNull
    private OccObservableList<@NonNull OcEngineApiAction> actions = Occ.list();

    // The tile tags the type may stand on; empty means "any tile" at the system level.
    @NonNull
    private OccObservableList<@NonNull OcEngineApiTileTag> tilesCanBeOn = Occ.list();

    // Hand-written so the flag carries @Override: Lombok skips the getter when a same-named
    // method exists.
    @Override
    public boolean isInvulnerable() {
        return invulnerable;
    }

}
