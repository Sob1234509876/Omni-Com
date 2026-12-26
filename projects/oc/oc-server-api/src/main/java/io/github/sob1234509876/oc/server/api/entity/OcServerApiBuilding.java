package io.github.sob1234509876.oc.server.api.entity;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.data.annotation.Id;

import java.util.List;

// A placed building. health and shield travel as decimal integer strings (parseable non-negative,
// possibly beyond long) because the quantities may exceed long; the server renders them off the
// engine's exact quantity values.
//
// Component summary (both nullable — a building without the component carries null and the client
// panel skips the section): the same live component snapshot the entity payload carries, read off
// the building's own components. The nested types are shared with OcServerApiEntity on purpose —
// the wire shapes are identical and the panel renders the same sections for either host. The
// snapshot is filled by the server's building converter at every payload build (REST chunk rows
// and the WS building change lines alike), so a selected warehouse answers factory and floor
// inventories without a second fetch.
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerApiBuilding implements OcInstanceView {

    public static final String ID_FIELD = "id";
    public static final String TYPE_NAME_FIELD = "typeName";
    public static final String DIMENSION_ID_FIELD = "dimensionId";
    public static final String X_FIELD = "x";
    public static final String Y_FIELD = "y";
    public static final String WIDTH_FIELD = "width";
    public static final String HEIGHT_FIELD = "height";
    public static final String HEALTH_FIELD = "health";
    public static final String SHIELD_FIELD = "shield";
    public static final String FACTORY_FIELD = "factory";
    public static final String INVENTORIES_FIELD = "inventories";
    public static final String OWNER_ID_FIELD = "ownerId";
    public static final String IS_BUILDING_FIELD = "isBuilding";
    public static final String TEAM_FIELD = "team";
    public static final String TURRET_ROTATION_FIELD = "turretRotation";
    public static final String MAX_HEALTH_FIELD = "maxHealth";
    public static final String MAX_SHIELD_FIELD = "maxShield";
    public static final String PORTALS_FIELD = "portals";

    @Id
    private long id;
    // Under-construction site body (translucent on the client, inoperable, no regeneration):
    // a Mongo document predating the field binds false (a complete building), which is exactly
    // the old-document compatibility the restore completion relies on. The wire key is pinned
    // to "isBuilding": Lombok's isBuilding() getter would otherwise serialize as "building",
    // which is not what the client reads (a site body never showed as one).
    private boolean isBuilding;

    // The getter carries the wire key (not the field): Jackson derives the property from the
    // accessor, so only an accessor-level annotation renames it.
    @JsonProperty(IS_BUILDING_FIELD)
    @Override
    public boolean isBuilding() {
        return isBuilding;
    }
    @NonNull
    private String typeName;
    private long dimensionId;
    private long x;
    private long y;
    private int width;
    private int height;
    @NonNull
    private String health;
    @NonNull
    private String shield;
    // The first factory component of the building (the PRODUCE/TRAIN command's componentId slot);
    // null while the type mounts no factory.
    @Nullable
    private OcServerApiEntity.Factory factory;
    // One entry per inventory component of the building (the LOAD/UNLOAD/TRANSFER inventory id
    // slots); null while the type mounts none. The element nullability is the shared entity
    // nested type's own invariant (its fields carry the @NonNull guarantees), so the qualified
    // type-use annotation the entity DTO writes stays implicit here.
    @Nullable
    private List<OcServerApiEntity.Inventory> inventories;
    // One entry per portal component the building mounts (the PORTAL command's componentId
    // slots); null while the type mounts none. The same quantized flow the entity rows carry.
    @Nullable
    private List<OcServerApiEntity.Portal> portals;
    // The player whose builder raised the building (the opening warehouse: its base's owner).
    // Null while nobody owns it. Persisted, so a restored building answers the inventory
    // ownership gates (TRANSFER source, LOAD source, INSTRUCTION_SET) for its owner again.
    @Nullable
    private Long ownerId;

    // The owning team's registry key, the same spelling the entity rows carry (the client maps
    // it to the selection-ring color).
    @Nullable
    private String team;

    // The first turret instance's facing in circles (turret posts); null without a turret.
    @Nullable
    private Double turretRotation;

    // Type maximums for the client's health/shield bars.
    @Nullable
    private String maxHealth;

    @Nullable
    private String maxShield;

}
