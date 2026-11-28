package io.github.sob1234509876.oc.server.api.command;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.data.annotation.Id;

import java.util.List;

/**
 * A player-issued command consumed by the game engine. {@code id},
 * {@code playerId}, {@code type} and {@code createTime} are always present;
 * every other field is a nullable payload slot, and a command is valid only
 * when exactly the slots its type requires are set:
 * <ul>
 *     <li>{@code MOVE}: {@code entityId} + {@code dimensionId} + {@code x} + {@code y} — move the entity to the position.</li>
 *     <li>{@code BUILD}: {@code componentId} (builder) + {@code recipeName} (building type) + {@code dimensionId} + {@code x} + {@code y} — construct the building type at the position.</li>
 *     <li>{@code PRODUCE}: {@code componentId} (factory or turret) + {@code recipeName} + {@code amount} — run the recipe {@code amount} times.</li>
 *     <li>{@code ATTACK}: {@code entityId} + {@code dimensionId} + {@code x} + {@code y} — attack-move the entity to the position.</li>
 *     <li>{@code TRANSFER}: {@code sourceInventoryId} + {@code targetInventoryId} + {@code recipeName} + {@code amount} — move items between the two inventories.</li>
 *     <li>{@code LOAD}: {@code entityId} (carrier) + {@code sourceInventoryId} + {@code recipeName} + {@code amount} — load items from the inventory into the carrier.</li>
 *     <li>{@code UNLOAD}: {@code entityId} (carrier) + {@code targetInventoryId} + {@code recipeName} + {@code amount} — unload items from the carrier into the inventory.</li>
 *     <li>{@code PORTAL}: {@code entityId} + {@code componentId} (portal) — teleport the entity through the portal.</li>
 *     <li>{@code INSTRUCTION_SET}: {@code instructionName} + {@code instructionMode} + {@code sourceInventoryId} + {@code targetInventoryId} + {@code amount} + {@code itemTags} — register a transfer instruction between the two inventories.</li>
 *     <li>{@code INSTRUCTION_CANCEL}: {@code instructionName} — cancel the named instruction.</li>
 * </ul>
 * {@code componentId} is the generic slot for the builder/factory/turret/carrier/portal component.
 */
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcApiCommand {

    public static final String ID_FIELD = "id";
    public static final String PLAYER_ID_FIELD = "playerId";
    public static final String TYPE_FIELD = "type";
    public static final String CREATE_TIME_FIELD = "createTime";
    public static final String ENTITY_ID_FIELD = "entityId";
    public static final String COMPONENT_ID_FIELD = "componentId";
    public static final String SOURCE_INVENTORY_ID_FIELD = "sourceInventoryId";
    public static final String TARGET_INVENTORY_ID_FIELD = "targetInventoryId";
    public static final String RECIPE_NAME_FIELD = "recipeName";
    public static final String AMOUNT_FIELD = "amount";
    public static final String DIMENSION_ID_FIELD = "dimensionId";
    public static final String X_FIELD = "x";
    public static final String Y_FIELD = "y";
    public static final String INSTRUCTION_NAME_FIELD = "instructionName";
    public static final String INSTRUCTION_MODE_FIELD = "instructionMode";
    public static final String ITEM_TAGS_FIELD = "itemTags";

    @Id
    private long id;
    private long playerId;
    @NonNull
    private OcApiCommandType type;
    private long createTime;
    @Nullable
    private Long entityId;
    @Nullable
    private Long componentId;
    @Nullable
    private Long sourceInventoryId;
    @Nullable
    private Long targetInventoryId;
    @Nullable
    private String recipeName;
    @Nullable
    private String amount;
    @Nullable
    private Long dimensionId;
    @Nullable
    private Double x;
    @Nullable
    private Double y;
    @Nullable
    private String instructionName;
    @Nullable
    private String instructionMode;
    @Nullable
    private List<String> itemTags;

}
