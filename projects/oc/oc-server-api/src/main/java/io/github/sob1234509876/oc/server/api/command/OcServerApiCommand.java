package io.github.sob1234509876.oc.server.api.command;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.data.annotation.Id;

import java.util.List;

// A player-issued command consumed by the game engine. id, playerId and createTime are always
// present; type is null only while the raw JSON omitted it (the server answers 400 for such
// commands — see OcServerCommandService#submit); every other field is a nullable payload slot,
// and a command is valid only when exactly the slots its type requires are set:
// - MOVE: entityId + dimensionId + x + y — move the entity to the position.
// - BUILD: componentId (builder) + recipeName (building type) + dimensionId + x + y — construct
//   the building type at the position.
// - PRODUCE: componentId (factory) + recipeName + amount — run the recipe amount times.
// - ATTACK: entityId + dimensionId + x + y — chase and attack the entity nearest the position.
// - ATTACK_MOVE: entityId + dimensionId + x + y — move the entity to the position and fight
//   anything on the way.
// - TRAIN: componentId (factory) + recipeName (training recipe) (+ optional rallyDimensionId +
//   rallyX + rallyY) — train one unit of the recipe's entity type; the trained unit walks to the
//   rally point when given.
// - BOARD: entityId (boarding entity) + componentId (carrier) — march the entity to the carrier's
//   vehicle and board it.
// - DEBARK: componentId (carrier) — pop every passenger of the carrier's vehicle back into the
//   world.
// - ACTION: entityId + actionName — run the named action mounted on the entity's type.
// - TRANSFER: sourceInventoryId + targetInventoryId + recipeName + amount — move items between
//   the two inventories.
// - LOAD: entityId (carrier) + sourceInventoryId + recipeName + amount — load items from the
//   inventory into the carrier.
// - UNLOAD: entityId (carrier) + targetInventoryId + recipeName + amount — unload items from the
//   carrier into the inventory.
// - PORTAL: entityId + componentId (portal) — teleport the entity through the portal.
// - ENTER_PORTAL: entityIds + portalId (the gate; componentId is accepted as the same slot) —
//   every listed entity of the player walks
//   up to the gate's footprint and goes through it (an engine order, see the order frames).
// - PAUSE_ORDERS / RESUME_ORDERS / CANCEL_ORDERS: entityId (an entity host or a building host)
//   (+ optional componentId: the factory/builder arm whose queue is meant; without it the
//   entity host's own queue).
// append (optional, default false) rides MOVE / ATTACK_MOVE / ATTACK / ENTER_PORTAL: false
// interrupts the executor's movement-class orders first, true appends to the queue.
// entityId is the entity (or, for the queue commands, building) host; entityIds is the
// ENTER_PORTAL entity list.
// - INSTRUCTION_SET: instructionName + instructionMode + sourceInventoryId + targetInventoryId +
//   amount + itemTags (+ optional loops + intervalTicks) — register a transfer instruction
//   between the two inventories.
// - INSTRUCTION_CANCEL: instructionName — cancel the named instruction.
// componentId is the generic slot for the builder/factory/carrier/portal component.
@Data
@NoArgsConstructor
public class OcServerApiCommand {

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
    public static final String UNIT_NAME_FIELD = "unitName";
    public static final String ACTION_NAME_FIELD = "actionName";
    public static final String RALLY_DIMENSION_ID_FIELD = "rallyDimensionId";
    public static final String RALLY_X_FIELD = "rallyX";
    public static final String RALLY_Y_FIELD = "rallyY";
    public static final String INSTRUCTION_NAME_FIELD = "instructionName";
    public static final String INSTRUCTION_MODE_FIELD = "instructionMode";
    public static final String ITEM_TAGS_FIELD = "itemTags";
    public static final String LOOPS_FIELD = "loops";
    public static final String INTERVAL_TICKS_FIELD = "intervalTicks";
    public static final String APPEND_FIELD = "append";
    public static final String ENTITY_IDS_FIELD = "entityIds";

    @Id
    private long id;
    private long playerId;
    // null while the raw JSON omitted type: the command still binds (the DTO must accept the
    // payload to answer 400 per the public contract — see OcServerCommandService#submit); only
    // validated commands carry a type.
    @Nullable
    private OcServerApiCommandType type;
    private long createTime;
    @Nullable
    private Long entityId;
    @Nullable
    private Long componentId;
    // The ENTER_PORTAL gate slot. The client names it portalId (the gate is addressed directly,
    // not as a builder/factory/carrier component); componentId answers for the same slot so the
    // command reads like PORTAL too. portalId wins when both travel.
    @Nullable
    private Long portalId;
    @Nullable
    private Long sourceInventoryId;
    @Nullable
    private Long targetInventoryId;
    @Nullable
    private String recipeName;
    // Parseable non-negative decimal integer; quantities may exceed long.
    @Nullable
    private String amount;
    @Nullable
    private Long dimensionId;
    @Nullable
    private Double x;
    @Nullable
    private Double y;
    // The TRAIN unit type name resolved against the entity type registry.
    @Nullable
    private String unitName;
    // The INSTRUCTION_SET lifecycle: how many completed rounds before the instruction unregisters
    // itself; 0 (the default for an absent slot) means unlimited rounds.
    private int loops;
    // The INSTRUCTION_SET rate limit: minimum tick distance between two actual dispatches; 0
    // (the default for an absent slot) disables throttling.
    private long intervalTicks;
    // The ACTION action name resolved against the target entity type's mounted actions.
    @Nullable
    private String actionName;
    // The TRAIN rally dimension id; present only with rallyX/rallyY.
    @Nullable
    private Long rallyDimensionId;
    // The TRAIN rally tile (floored server-side); optional, null keeps the unit in place.
    @Nullable
    private Double rallyX;
    // The TRAIN rally tile (floored server-side); optional, null keeps the unit in place.
    @Nullable
    private Double rallyY;
    @Nullable
    private String instructionName;
    @Nullable
    private String instructionMode;
    @Nullable
    private List<String> itemTags;
    // The ENTER_PORTAL entity list: every entity api id that should go through the gate.
    @Nullable
    private List<@NonNull Long> entityIds;
    // The queue discipline of MOVE / ATTACK_MOVE / ATTACK / ENTER_PORTAL / MOVE_GROUP: false
    // (or absent) interrupts the movement-class orders first, true appends like every other
    // order.
    @Nullable
    private Boolean append;
    // MOVE_GROUP only: true = attack-move (fight on the way), false/absent = plain move.
    @Nullable
    private Boolean attackMove;

}
