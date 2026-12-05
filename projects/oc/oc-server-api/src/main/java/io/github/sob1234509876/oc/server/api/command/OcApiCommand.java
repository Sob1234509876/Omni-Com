package io.github.sob1234509876.oc.server.api.command;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.data.annotation.Id;

import java.util.List;

/**
 * A player-issued command consumed by the game engine. {@code id},
 * {@code playerId} and {@code createTime} are always present; {@code type} is
 * {@code null} only while the raw JSON omitted it (the server answers 400 for
 * such commands — see {@code OcServerCommandService#submit}); every other field
 * is a nullable payload slot, and a command is valid only
 * when exactly the slots its type requires are set:
 * <ul>
 *     <li>{@code MOVE}: {@code entityId} + {@code dimensionId} + {@code x} + {@code y} — move the entity to the position.</li>
 *     <li>{@code BUILD}: {@code componentId} (builder) + {@code recipeName} (building type) + {@code dimensionId} + {@code x} + {@code y} — construct the building type at the position.</li>
 *     <li>{@code PRODUCE}: {@code componentId} (factory) + {@code recipeName} + {@code amount} — run the recipe {@code amount} times.</li>
 *     <li>{@code ATTACK}: {@code entityId} + {@code dimensionId} + {@code x} + {@code y} — chase and attack the entity nearest the position.</li>
 *     <li>{@code ATTACK_MOVE}: {@code entityId} + {@code dimensionId} + {@code x} + {@code y} — move the entity to the position and fight anything on the way.</li>
 *     <li>{@code TRAIN}: {@code componentId} (factory) + {@code recipeName} (training recipe) (+ optional {@code rallyDimensionId} + {@code rallyX} + {@code rallyY}) — train one unit of the recipe's entity type; the trained unit walks to the rally point when given.</li>
 *     <li>{@code BOARD}: {@code entityId} (boarding entity) + {@code componentId} (carrier) — march the entity to the carrier's vehicle and board it.</li>
 *     <li>{@code DEBARK}: {@code componentId} (carrier) — pop every passenger of the carrier's vehicle back into the world.</li>
 *     <li>{@code ACTION}: {@code entityId} + {@code actionName} — run the named action mounted on the entity's type.</li>
 *     <li>{@code TRANSFER}: {@code sourceInventoryId} + {@code targetInventoryId} + {@code recipeName} + {@code amount} — move items between the two inventories.</li>
 *     <li>{@code LOAD}: {@code entityId} (carrier) + {@code sourceInventoryId} + {@code recipeName} + {@code amount} — load items from the inventory into the carrier.</li>
 *     <li>{@code UNLOAD}: {@code entityId} (carrier) + {@code targetInventoryId} + {@code recipeName} + {@code amount} — unload items from the carrier into the inventory.</li>
 *     <li>{@code PORTAL}: {@code entityId} + {@code componentId} (portal) — teleport the entity through the portal.</li>
     *     <li>{@code INSTRUCTION_SET}: {@code instructionName} + {@code instructionMode} + {@code sourceInventoryId} + {@code targetInventoryId} + {@code amount} + {@code itemTags} (+ optional {@code loops} + {@code intervalTicks}) — register a transfer instruction between the two inventories.</li>
 *     <li>{@code INSTRUCTION_CANCEL}: {@code instructionName} — cancel the named instruction.</li>
 * </ul>
 * {@code componentId} is the generic slot for the builder/factory/carrier/portal component.
 */
@Data
@NoArgsConstructor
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

    @Id
    private long id;
    private long playerId;
    /**
     * {@code null} while the raw JSON omitted {@code type}: the command still binds (the DTO must
     * accept the payload to answer 400 per the public contract — see
     * {@code OcServerCommandService#submit}); only validated commands carry a type.
     */
    @Nullable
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
    /** The TRAIN unit type name resolved against the entity type registry. */
    @Nullable
    private String unitName;
    /**
     * The INSTRUCTION_SET lifecycle: how many completed rounds before the instruction unregisters
     * itself; {@code 0} (the default for an absent slot) means unlimited rounds.
     */
    private int loops;
    /**
     * The INSTRUCTION_SET rate limit: minimum tick distance between two actual dispatches; {@code 0}
     * (the default for an absent slot) disables throttling.
     */
    private long intervalTicks;
    /** The ACTION action name resolved against the target entity type's mounted actions. */
    @Nullable
    private String actionName;
    /** The TRAIN rally dimension id; present only with {@code rallyX}/{@code rallyY}. */
    @Nullable
    private Long rallyDimensionId;
    /** The TRAIN rally tile (floored server-side); optional, {@code null} keeps the unit in place. */
    @Nullable
    private Double rallyX;
    /** The TRAIN rally tile (floored server-side); optional, {@code null} keeps the unit in place. */
    @Nullable
    private Double rallyY;
    @Nullable
    private String instructionName;
    @Nullable
    private String instructionMode;
    @Nullable
    private List<String> itemTags;

}
