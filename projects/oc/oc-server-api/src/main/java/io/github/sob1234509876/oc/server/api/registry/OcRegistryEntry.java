package io.github.sob1234509876.oc.server.api.registry;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;

// One GET /public/oc/registry entry: the registry value's identity projection (name,
// displayName, description, creationTime) plus the optional texture/icon links. name stays the
// registration name (the type's nameKey, the client's capability sniffing matches on it);
// displayName and description are the language pack's rendering of the name and description
// keys under the requested lang parameter, falling back to the key itself when no pack entry
// answers for it. textureUrl rides on entity and building entries, iconUrl on item entries;
// both are relative /public/oc/texture paths the client resolves against its request layer
// base url, and both are absent when the content type carries no texture/icon of its own (the
// client falls back to its vector rendering then).
//
// Entity entries additionally carry the type's movement kinematics (maxSpeed and the
// acceleration/deceleration ramps, in tiles per tick and tiles per tick squared — the units
// OcEngineMovementSystem integrates). The client's movement prediction replays the server's
// kinematic model from them and reconciles against server positions; every other kind answers
// null for all three, and an entity kind from an older server answers null too (the client
// falls back to pure position extrapolation then).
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

    // The recipe's input rows (item registry key + exact amount string); present on recipe
    // entries, absent elsewhere. The client renders the cost list and pre-checks the payer's
    // stock from it.
    @Nullable
    private java.util.List<@NonNull OcRegistryInput> inputs;

}
