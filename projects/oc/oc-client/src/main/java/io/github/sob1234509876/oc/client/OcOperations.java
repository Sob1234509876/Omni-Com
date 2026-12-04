package io.github.sob1234509876.oc.client;

import io.github.sob1234509876.oc.server.api.command.OcApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcApiCommandType;
import io.github.sob1234509876.oc.server.api.entity.OcApiEntity;
import io.github.sob1234509876.oc.server.api.instruction.OcApiInstruction;
import io.github.sob1234509876.oc.server.api.player.OcApiPlayer;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;

import java.util.List;
import java.util.Map;

/**
 * The full OC game-server REST surface, endpoint-for-endpoint from the oc-server 1.0a
 * controllers. The public reads (world bootstrap, chunk views, chunk entities) need no token;
 * the private surface (player, instructions, command) is authenticated with the OSA-issued
 * JWT -- oc-server verifies the same token OSA signed, it never issues its own. Inject it via
 * {@link #setJwt(String)} and every request carries it as {@code Authorization: Bearer ...}.
 *
 * <p>Error contract: any error status throws {@link io.github.sob1234509876.oc.client.exception.OcClientError}
 * with the server's {@code description} header (falling back to the {@code /error} JSON's
 * {@code error} field and finally the status phrase); transport failures use status 0. Success
 * responses always carry the JSON body shown by the controllers.
 */
public interface OcOperations extends InitializingBean, DisposableBean {

    // ------------------------------------------------------------------
    // Public reads
    // ------------------------------------------------------------------

    /**
     * The world bootstrap: the world document plus every dimension as its DTO. The natural
     * first call of a game session -- everything else keys off the dimension ids it returns.
     */
    @NonNull
    OcWorldBootstrap getWorld();

    /**
     * One chunk: tile palette and grid plus the live entities and buildings. {@code x}/{@code y}
     * are chunk coordinates (tile/64), not tile coordinates.
     */
    @NonNull
    OcChunkView getChunk(long dimensionId, long x, long y);

    /** The mobile entities standing in one chunk (bullets excluded). */
    @NonNull
    List<@NonNull OcApiEntity> getEntities(long dimensionId, long x, long y);

    // ------------------------------------------------------------------
    // Private surface (JWT required server-side)
    // ------------------------------------------------------------------

    /**
     * Submits one player command to {@code POST /private/command}. The payload slots align with
     * the {@link OcApiCommand} fields and travel as one JSON body (Content-Type application/json,
     * camelCase fields bound server-side with Jackson); a command is valid only when exactly the
     * slots its type requires are set (the engine validates the exactly-once semantics, violations
     * answer with the shared error contract):
     * <ul>
     *     <li>{@code MOVE}: {@code entityId} + {@code dimensionId} + {@code x} + {@code y} -- move the entity to the position.</li>
     *     <li>{@code BUILD}: {@code componentId} (builder) + {@code recipeName} (building type) + {@code dimensionId} + {@code x} + {@code y} -- construct the building type at the position.</li>
     *     <li>{@code PRODUCE}: {@code componentId} (factory) + {@code recipeName} + {@code amount} -- run the recipe {@code amount} times.</li>
     *     <li>{@code ATTACK}: {@code entityId} + {@code dimensionId} + {@code x} + {@code y} -- chase and attack the entity nearest the position (a building under the position is a valid target too).</li>
     *     <li>{@code ATTACK_MOVE}: {@code entityId} + {@code dimensionId} + {@code x} + {@code y} -- move the entity to the position and fight anything on the way.</li>
     *     <li>{@code TRAIN}: {@code componentId} (factory) + {@code recipeName} (training recipe) (+ optional {@code rallyDimensionId} + {@code rallyX} + {@code rallyY}) -- train one unit of the recipe's entity type.</li>
     *     <li>{@code BOARD}: {@code entityId} (boarding entity) + {@code componentId} (carrier) -- march the entity to the carrier's vehicle and board it.</li>
     *     <li>{@code DEBARK}: {@code componentId} (carrier) -- pop every passenger of the carrier's vehicle back into the world.</li>
     *     <li>{@code ACTION}: {@code entityId} + {@code actionName} -- run the named action mounted on the entity's type.</li>
     *     <li>{@code TRANSFER}: {@code sourceInventoryId} + {@code targetInventoryId} + {@code recipeName} + {@code amount} -- move items between the two inventories.</li>
     *     <li>{@code LOAD}: {@code entityId} (carrier) + {@code sourceInventoryId} -- load goods from the inventory into the carrier.</li>
     *     <li>{@code UNLOAD}: {@code entityId} (carrier) + {@code targetInventoryId} -- unload goods from the carrier into the inventory.</li>
     *     <li>{@code PORTAL}: {@code entityId} + {@code componentId} (portal) -- teleport the entity through the portal.</li>
     *     <li>{@code INSTRUCTION_SET}: {@code instructionName} + {@code instructionMode} + {@code sourceInventoryId} + {@code targetInventoryId} + {@code amount} + {@code itemTags} (+ optional {@code loops} + {@code intervalTicks}) -- register a transfer instruction between the two inventories.</li>
     *     <li>{@code INSTRUCTION_CANCEL}: {@code instructionName} -- cancel the named instruction.</li>
     * </ul>
     * {@code componentId} is the generic slot for the builder/factory/carrier/portal component.
     * {@code id}, {@code playerId} and {@code createTime} are stamped server-side and the saved
     * command echoes back on success. The command type serializes as its kebab-case wire name
     * ({@code "move"}, {@code "attack-move"}, {@code "instruction-set"}, ...).
     *
     * @param type             the command vocabulary entry, decides which payload slots are required
     * @param itemTags         the INSTRUCTION_SET item filter tags, sent as one JSON string array
     * @param rallyDimensionId the TRAIN rally dimension; only together with {@code rallyX}/{@code rallyY}
     * @param loops            the INSTRUCTION_SET lifecycle rounds; 0 (the default) = unlimited
     * @param intervalTicks    the INSTRUCTION_SET dispatch throttle in ticks; 0 = unthrottled
     * @return the archived command echo with the server-stamped id/playerId/createTime
     */
    @NonNull
    OcApiCommand submitCommand(@NonNull OcApiCommandType type, @Nullable Long entityId, @Nullable Long componentId,
            @Nullable Long sourceInventoryId, @Nullable Long targetInventoryId, @Nullable String recipeName,
            @Nullable String amount, @Nullable Long dimensionId, @Nullable Double x, @Nullable Double y,
            @Nullable String instructionName, @Nullable String instructionMode, @Nullable List<String> itemTags,
            @Nullable String unitName, @Nullable String actionName,
            @Nullable Long rallyDimensionId, @Nullable Double rallyX, @Nullable Double rallyY,
            int loops, long intervalTicks);

    /**
     * One owned entity's order queue snapshot from {@code GET /private/orders}: the current order
     * summary ({@code current} map, {@code null} while idle), {@code progress} (Natural spelling),
     * {@code fraction}, {@code state} and the {@code pending} summaries. Errors follow the shared
     * {@link io.github.sob1234509876.oc.client.exception.OcClientError} contract.
     */
    @NonNull
    Map<@NonNull String, @Nullable Object> getOrders(long entityId);

    /**
     * The authenticated player of the stored token. The first call stages the avatar spawn
     * server-side, so the private surface is playable at once.
     */
    @NonNull
    OcApiPlayer getPlayer();

    /** Every standing instruction the player claimed with INSTRUCTION_SET (in-memory ownership). */
    @NonNull
    List<@NonNull OcApiInstruction> getInstructions();

    // ------------------------------------------------------------------
    // JWT state
    // ------------------------------------------------------------------

    /**
     * Injects the OSA-issued JWT (oc-server verifies the same token OSA signed; it never issues
     * its own). Pass {@code null} or an empty string to clear it.
     */
    void setJwt(@Nullable String jwt);

    /** Drops the stored token. */
    void clearJwt();

}
