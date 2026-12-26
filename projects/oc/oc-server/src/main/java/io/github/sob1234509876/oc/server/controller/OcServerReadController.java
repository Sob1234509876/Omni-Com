package io.github.sob1234509876.oc.server.controller;

import io.github.sob1234509876.oc.server.api.entity.OcInstanceView;
import io.github.sob1234509876.oc.server.api.instruction.OcServerApiInstruction;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayer;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayerEntity;
import io.github.sob1234509876.oc.server.service.OcServerChunkView;
import io.github.sob1234509876.oc.server.service.OcServerPlayerService;
import io.github.sob1234509876.oc.server.service.OcServerReadService;
import io.github.sob1234509876.osa.api.OsaApiUser;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@RequiredArgsConstructor
@RestController
public class OcServerReadController {

    @NonNull
    private OcServerReadService ocServerReadService;

    @NonNull
    private OcServerPlayerService ocServerPlayerService;

    @GetMapping("/public/oc/world/bootstrap")
    public ResponseEntity<@NonNull Map<@NonNull String, @NonNull Object>> bootstrap() {
        return ocServerReadService.bootstrap();
    }

    // The latency probe: {"serverTime": epoch millis} for RTT measurement and clock alignment.
    @GetMapping("/public/oc/ping")
    public ResponseEntity<@NonNull Map<@NonNull String, @NonNull Object>> ping() {
        return ocServerReadService.ping();
    }

    // One chunk: tile palette and grid plus the live entities and buildings. x/y are chunk
    // coordinates (tile/64), not tile coordinates.
    @GetMapping("/public/oc/chunk")
    public ResponseEntity<@Nullable OcServerChunkView> getChunk(@RequestParam("dimensionId") long dimensionId,
                                                      @RequestParam("x") long x,
                                                      @RequestParam("y") long y) {
        return ocServerReadService.getChunk(dimensionId, x, y);
    }

    // The live rows (entities, then buildings) of the chunk that contains the world tile
    // coordinate (x, y): x/y are tile coordinates (a camera or player position), the server
    // maps them onto the containing chunk. One JSON array of OcInstanceView rows. The /public/oc/chunk endpoint above keeps chunk coordinates (tile/64).
    @GetMapping("/public/oc/entities")
    public ResponseEntity<@Nullable List<@NonNull OcInstanceView>> getEntities(@RequestParam("dimensionId") long dimensionId,
                                                                  @RequestParam("x") long x,
                                                                  @RequestParam("y") long y) {
        return ocServerReadService.getEntities(dimensionId, x, y);
    }

    @GetMapping("/private/oc/player")
    public ResponseEntity<@NonNull OcServerApiPlayer> getPlayer(@AuthenticationPrincipal @NonNull OsaApiUser me) {
        var player = ocServerPlayerService.currentPlayer(me);
        return ocServerReadService.getPlayer(player);
    }

    // The full entity projection behind GET /public/oc/entity?id=: the entity-changed ID
    // channel's pull side, single-id form (detail changes notify by id, the client pulls this).
    // Same wire shape an entity-update row used to carry, WITH the four component detail slots;
    // resolves across every loaded dimension. 404 (description header) when the id is not live
    // — the client drops the fetch silently, the remove frames own deletion.
    @GetMapping(value = "/public/oc/entity", params = "id")
    public ResponseEntity<@Nullable OcInstanceView> getEntity(@RequestParam("id") long id) {
        return ocServerReadService.getEntity(id);
    }

    // The batch form of the endpoint above, GET /public/oc/entity?ids=1,2,3 (comma separated
    // api ids, entities and buildings, at most 256): one JSON array of OcInstanceView rows.
    // The entity-changed frame reports moving/wounded ids several times a second and the client
    // pulls them all here in one request. Same security and CORS surface as the single-id form
    // (public read). Ids not live are omitted from the array; a malformed or oversized id
    // list is 400 (description header).
    @GetMapping(value = "/public/oc/entity", params = "ids")
    public ResponseEntity<@Nullable List<@NonNull OcInstanceView>> getEntities(
            @RequestParam("ids") @NonNull String ids) {
        return ocServerReadService.getEntities(ids);
    }

    // The player's own entity position: the client's "jump the camera to my unit" button data
    // source. 404 (with the description header) when the entity is not spawned yet or not live.
    @GetMapping("/private/oc/player/entity")
    public ResponseEntity<@Nullable OcServerApiPlayerEntity> getPlayerEntity(@AuthenticationPrincipal @NonNull OsaApiUser me) {
        var player = ocServerPlayerService.currentPlayer(me);
        return ocServerReadService.getPlayerEntity(player);
    }

    @GetMapping("/private/oc/instructions")
    public ResponseEntity<@NonNull List<@NonNull OcServerApiInstruction>> getInstructions(@AuthenticationPrincipal @NonNull OsaApiUser me) {
        var player = ocServerPlayerService.currentPlayer(me);
        return ocServerReadService.getInstructions(player);
    }

    // One owned entity's order queue snapshot (current order summary, progress, fraction, state,
    // pending summaries); a client reads it after an entity add and then follows the
    // order-update websocket frames. entityId is the host: an entity (its own mixed queue), or
    // the building a component hangs off — then componentId names the factory/builder arm whose
    // queue is read (an entity host may name an arm the same way).
    @GetMapping("/private/oc/orders")
    public ResponseEntity<@Nullable Map<@NonNull String, @NonNull Object>> getOrders(@AuthenticationPrincipal @NonNull OsaApiUser me,
                                                                           @RequestParam("entityId") long entityId,
                                                                           @RequestParam(value = "componentId", required = false) @Nullable Long componentId) {
        var player = ocServerPlayerService.currentPlayer(me);
        return ocServerReadService.getOrders(player, entityId, componentId);
    }

}
