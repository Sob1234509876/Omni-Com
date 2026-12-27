package io.github.sob1234509876.oc.server.api.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.data.annotation.Id;

import java.util.List;

// A mobile entity of the game. health and shield travel as decimal integer strings (parseable
// non-negative, possibly beyond long) because the quantities may exceed long; the server renders
// them off the engine's exact quantity values.
//
// Component summary (all four nullable — an entity without the component carries null and the
// client panel skips the section): the live component snapshot the selection panel renders.
// Quantities are decimal strings like health/shield; item names are registry keys. The snapshot
// is filled by the server's entity converter at every payload build (REST chunk entities, WS
// snapshot and entity-update lines alike), so the client's entityDetails path reads it straight
// off the entity rows it already receives.
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerApiEntity implements OcInstanceView {

    public static final String ID_FIELD = "id";
    public static final String TYPE_NAME_FIELD = "typeName";
    public static final String DIMENSION_ID_FIELD = "dimensionId";
    public static final String X_FIELD = "x";
    public static final String Y_FIELD = "y";
    public static final String ROTATION_FIELD = "rotation";
    public static final String RADIUS_FIELD = "radius";
    public static final String HEALTH_FIELD = "health";
    public static final String SHIELD_FIELD = "shield";
    public static final String FACTORY_FIELD = "factory";
    public static final String CARRIERS_FIELD = "carriers";
    public static final String INVENTORIES_FIELD = "inventories";
    public static final String BUILDER_FIELD = "builder";
    public static final String TEAM_FIELD = "team";
    public static final String TURRET_ROTATION_FIELD = "turretRotation";
    public static final String MAX_HEALTH_FIELD = "maxHealth";
    public static final String MAX_SHIELD_FIELD = "maxShield";
    public static final String OWNER_ID_FIELD = "ownerId";
    public static final String PORTALS_FIELD = "portals";

    @Id
    private long id;
    @NonNull
    private String typeName;
    private long dimensionId;
    private double x;
    private double y;
    private double rotation;
    private double radius;
    @NonNull
    private String health;
    @NonNull
    private String shield;
    @Nullable
    private Factory factory;
    // Legacy single-carrier slot: documents saved before carriers became a list still carry
    // this property, so it stays mapped for reads (the converter fills carriers instead and the
    // wire never emits it). Carrier state is not restored from documents anyway.
    @Nullable
    @JsonIgnore
    private Carrier carrier;

    // Every carrier component of the entity with its cargo, hold capacity and used crew slots;
    // null when the type mounts no carrier. The client draws one capacity bar per carrier.
    @Nullable
    private List<@NonNull Carrier> carriers;

    // The legacy slot stays off the wire (the accessor carries the annotation, not the field
    // alone, so Jackson's getter discovery cannot bring it back).
    @JsonIgnore
    public @Nullable Carrier getCarrier() {
        return carrier;
    }
    @Nullable
    private List<@NonNull Inventory> inventories;
    @Nullable
    private Builder builder;

    // The owning team's registry key (the client maps it to the selection-ring color).
    @Nullable
    private String team;

    // The first turret instance's facing in circles (tanks); null when the type mounts no
    // turret. It rides the full rows (the entity-changed by-id pull and the 250 ms poll);
    // a quantized change files the id on the entity-changed channel.
    @Nullable
    private Double turretRotation;

    // Type maximums for the client's health/shield bars (decimal strings, same spelling as
    // health/shield).
    @Nullable
    private String maxHealth;

    @Nullable
    private String maxShield;
    // The player the instance is claimed for (the avatar, a trained unit, a built carrier):
    // the MOVEMENT/ATTACK/TRAIN and inventory ownership gates answer through it. Null while
    // nobody owns the instance (a night spawn, a restored document written before owners were
    // persisted). Persisted, so a restored unit stays its player's after a restart.
    @Nullable
    private Long ownerId;

    // One entry per portal component the entity mounts (the PORTAL command's componentId
    // slots); null while the type mounts none. The client draws one flow bar per entry.
    @Nullable
    private List<@NonNull Portal> portals;

    // The first factory component of the entity: the production slot the panel renders.
    @Data
    @NoArgsConstructor
    @RequiredArgsConstructor
    public static class Factory {

        public static final String ID_FIELD = "id";
        public static final String BATCH_SIZE_FIELD = "batchSize";
        public static final String SPEED_MULTIPLIER_FIELD = "speedMultiplier";
        public static final String RECIPE_NAME_FIELD = "recipeName";
        public static final String TYPE_NAME_FIELD = "typeName";

        // The component instance id — the PRODUCE/TRAIN command's componentId slot.
        private long id;
        // The factory component's type registry key: which recipes this factory may run (the
        // registry recipe entries' recipeUsers list names it).
        @Nullable
        private String typeName;
        @NonNull
        private String batchSize;
        @NonNull
        private String speedMultiplier;
        // The executing order's recipe (production or train), null while the queue is idle.
        @Nullable
        private String recipeName;
    }

    // One carrier component of the entity: its boarded cargo grouped by body type plus the
    // capacity figures the client's capacity bar draws from (usedSpace / maxSize, decimal
    // strings like every quantity on the wire).
    @Data
    @NoArgsConstructor
    @RequiredArgsConstructor
    public static class Carrier {

        public static final String ID_FIELD = "id";
        public static final String CARGO_FIELD = "cargo";
        public static final String MAX_SIZE_FIELD = "maxSize";
        public static final String USED_SPACE_FIELD = "usedSpace";

        // The component instance id — the BOARD/DEBARK command's componentId slot.
        private long id;
        @NonNull
        private List<@NonNull CargoEntry> cargo;
        // The hold's capacity in crew slots and the sum of its passengers' crewSize weights.
        @NonNull
        private String maxSize;
        @NonNull
        private String usedSpace;
    }

    // One boarded body kind of a carrier: the entity type registry key plus the head count.
    @Data
    @NoArgsConstructor
    @RequiredArgsConstructor
    public static class CargoEntry {

        public static final String TYPE_NAME_FIELD = "typeName";
        public static final String COUNT_FIELD = "count";

        @NonNull
        private String typeName;
        private long count;
    }

    // One inventory component with its item entries. The wire payloads (REST chunk rows, WS
    // frames) truncate the item list per inventory (see the converter's cap) and flag the cut
    // with truncated, so a full floor never bloats a frame; the persisted documents carry the
    // uncapped list instead — they are what a chunk load restore rebuilds the stock from, and
    // saving and restoring stay symmetric over this one field.
    @Data
    @NoArgsConstructor
    @RequiredArgsConstructor
    public static class Inventory {

        public static final String ID_FIELD = "id";
        public static final String ITEMS_FIELD = "items";
        public static final String TRUNCATED_FIELD = "truncated";

        // The inventory instance id — the LOAD/UNLOAD/TRANSFER command's inventory id slot.
        private long id;
        @NonNull
        private List<@NonNull ItemEntry> items;
        private boolean truncated;
    }

    // One portal component of the host with its flow budget: the component instance id and the
    // decimal flow/maxFlow strings. flow is quantized to the wire step — max(5% of the budget,
    // 1 unit) — so the per-tick refill changes the row (and the persisted document) only on a
    // step crossing; a full budget carries flow == maxFlow.
    @Data
    @NoArgsConstructor
    @RequiredArgsConstructor
    public static class Portal {

        public static final String ID_FIELD = "id";
        public static final String FLOW_FIELD = "flow";
        public static final String MAX_FLOW_FIELD = "maxFlow";

        // The component instance id — the PORTAL command's componentId slot.
        private long id;
        @NonNull
        private String flow;
        @NonNull
        private String maxFlow;
    }

    // One item stack of an inventory: the item registry key plus the decimal amount string.
    @Data
    @NoArgsConstructor
    @RequiredArgsConstructor
    public static class ItemEntry {

        public static final String NAME_FIELD = "name";
        public static final String AMOUNT_FIELD = "amount";

        @NonNull
        private String name;
        @NonNull
        private String amount;
    }

    // The first builder component of the entity; presence of the field is the "builds" flag,
    // speed is the build work per tick as a decimal string.
    @Data
    @NoArgsConstructor
    @RequiredArgsConstructor
    public static class Builder {

        public static final String ID_FIELD = "id";
        public static final String SPEED_FIELD = "speed";

        // The component instance id — the BUILD command's componentId slot.
        private long id;
        @NonNull
        private String speed;
    }

}
