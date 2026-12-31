package io.github.sob1234509876.oc.server.api.registry;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

// One GET /public/oc/registry entry: the registry value's identity projection (name,
// displayName, description, creationTime) plus the optional texture/icon links. name stays the
// registration name (the type's nameKey, the client's capability sniffing matches on it);
// displayName and description are the language pack's rendering of the name and description
// keys under the requested lang parameter, falling back to the key itself when no pack entry
// answers for it. textureUrl rides on entity and building entries, iconUrl on item entries;
// both are relative /public/oc/texture paths the client resolves against its request layer
// base url, and both are absent when the content type carries no texture/icon of its own (the
// client falls back to its vector rendering then). turretTextureUrl rides on entity and
// building entries whose type carries a turret, pointing at the first turret's own texture
// (kind=turret); absent when the type mounts no turret or that turret carries no texture, in
// which case the client falls back to its vector turret.
// Building entries additionally carry the build-preview data: the tile footprint
// (width x height) and the tile-tag name keys the type may stand on (an empty list means no
// ground constraint). Build recipe entries carry the same two fields taken from their output
// building plus output (the output building's registry name), so a build picker can draw the
// preview from the recipe alone; every other kind/recipe family answers null for all three.
//
// Entity entries additionally carry the type's movement kinematics (maxSpeed and the
// acceleration/deceleration ramps, in tiles per tick and tiles per tick squared — the units
// OcEngineMovementSystem integrates). The client currently does no prediction (positions are
// written straight from the server rows) and only passes them through; every other kind
// answers null for all three.
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcRegistryEntry {

    public static final String NAME_FIELD = "name";
    public static final String DISPLAY_NAME_FIELD = "displayName";
    public static final String DESCRIPTION_FIELD = "description";
    public static final String CREATION_TIME_FIELD = "creationTime";
    public static final String TEXTURE_URL_FIELD = "textureUrl";
    public static final String ICON_URL_FIELD = "iconUrl";
    public static final String MAX_SPEED_FIELD = "maxSpeed";
    public static final String ACCELERATION_SPEED_FIELD = "accelerationSpeed";
    public static final String DECELERATION_SPEED_FIELD = "decelerationSpeed";
    public static final String ROTATION_SPEED_FIELD = "rotationSpeed";
    public static final String CATEGORY_FIELD = "category";
    public static final String RECIPE_USERS_FIELD = "recipeUsers";
    public static final String TURRET_RANGE_FIELD = "turretRange";
    public static final String TURRET_TEXTURE_URL_FIELD = "turretTextureUrl";
    public static final String FOOTPRINT_FIELD = "footprint";
    public static final String TILES_CAN_BE_ON_FIELD = "tilesCanBeOn";
    public static final String OUTPUT_FIELD = "output";

    @NonNull
    private String name;

    // The language pack resolved display text of the name key; key itself on resolution miss.
    @NonNull
    private String displayName;

    @NonNull
    private String description;

    private long creationTime;

    @Nullable
    private String textureUrl;

    @Nullable
    private String iconUrl;

    // The movement kinematics of an entity type (tiles per tick, ramps in tiles per tick
    // squared); null on every non-entity kind.
    @Nullable
    private Double maxSpeed;

    @Nullable
    private Double accelerationSpeed;

    @Nullable
    private Double decelerationSpeed;

    // The type's turning rate in circles per tick (1.0 = a full turn in one tick); client-side
    // turret/body facing interpolation replays the server's rotateToward from it.
    @Nullable
    private Double rotationSpeed;

    // Recipe-family tag on recipe entries: "produce" (crafting), "train", "build" — the picker
    // filter's exact-match key. Absent on every other kind.
    @Nullable
    private String category;

    // The types allowed to run this recipe: factory type keys for produce/train recipes, builder
    // arm type keys for build recipes. A factory offers only the recipes listing it; absent on
    // non-recipe entries and on an older server.
    @Nullable
    private List<@NonNull String> recipeUsers;

    // The recipe's input rows (item registry key + exact amount string); present on recipe
    // entries, absent elsewhere. The client renders the cost list and pre-checks the payer's
    // stock from it.
    @Nullable
    private java.util.List<@NonNull OcRegistryInput> inputs;

    // The weapon range of a turret-carrying entity or building type, in tiles: the largest
    // bullet lifespan x speed over its turrets (the range OcEngineCombatSystem derives for
    // target acquisition). The client draws the selection range circle from it. Absent on
    // types without a turret and on every other kind.
    @Nullable
    private Double turretRange;

    // The turret layer's texture of a turret-carrying entity or building type: the first
    // turret's texture (the same turret the snapshot's turretRotation tracks), as a relative
    // /public/oc/texture?kind=turret&name=... path. Absent when the type mounts no turret or
    // its first turret has no texture of its own (the client then falls back to its vector
    // turret), and on every non-entity/non-building kind.
    @Nullable
    private String turretTextureUrl;

    // The tile footprint (width x height) of a building or of the building a build recipe
    // produces: the cells the client preview must span. Absent on every other kind.
    @Nullable
    private Footprint footprint;

    // The tile-tag name keys whose ground the building may stand on, in the type's list order.
    // Empty on a building/build recipe means no ground constraint; absent on every other kind.
    @Nullable
    private List<@NonNull String> tilesCanBeOn;

    // On build recipe entries: the registry name of the building the recipe produces. Absent on
    // every other recipe family and on every non-recipe kind.
    @Nullable
    private String output;

    // The footprint JSON shape {width, height}: a wrapper so the client reads footprint.width /
    // footprint.height instead of a positional pair.
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Footprint {

        private int width;

        private int height;

    }

}
