package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiAction;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBullet;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrier;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactory;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventory;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortal;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilder;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTileTag;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.render.OcEngineBuildingRender;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.net.URL;
import java.util.Optional;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding}: the type
 * half of the building pair, including the footprint size a build order places on the grid.
 */
@Data
public class OcEngineBuilding implements OcEngineApiBuilding {

    @NonNull
    private String name;

    @NonNull
    private String description;

    private final long creationTime;

    private int width = 1;

    private int height = 1;

    @NonNull
    private NaturalNumber maxHealth = Natural.ONE;

    @NonNull
    private NaturalNumber healthRegenerationRate = Natural.ZERO;

    @NonNull
    private NaturalNumber maxShield = Natural.ZERO;

    @NonNull
    private NaturalNumber shieldRegenerationRate = Natural.ZERO;

    @NonNull
    private Optional<@Nullable URL> texture = Optional.empty();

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

    /** The skills clients can call on the type's instances; empty until content mounts actions. */
    @NonNull
    private OccObservableList<@NonNull OcEngineApiAction> actions = Occ.list();

    /** The tile tags the type may stand on; empty means "any tile" at the system level. */
    @NonNull
    private OccObservableList<@NonNull OcEngineApiTileTag> tilesCanBeOn = Occ.list();

}
