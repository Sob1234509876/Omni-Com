package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.server.api.entity.OcInstanceView;
import io.github.sob1234509876.oc.server.api.instruction.OcServerApiInstruction;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayer;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayerEntity;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.http.ResponseEntity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// The read side the controllers delegate to: world bootstrap, chunk views, chunk entities, the
// private player endpoint (which also stages player provisioning) and the player's instructions.
// Errors follow the shared contract: status code plus description header, no JSON body.
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerReadService {

    @NonNull
    private OcServerEngineService ocServerEngineService;

    public ResponseEntity<@NonNull Map<@NonNull String, @NonNull Object>> bootstrap() {
        return ResponseEntity.ok(ocServerEngineService.bootstrap());
    }

    // The latency probe: one wall clock stamp so the client can measure RTT against it and align
    // its own clock with the server's.
    public ResponseEntity<@NonNull Map<@NonNull String, @NonNull Object>> ping() {
        var out = new LinkedHashMap<String, Object>();
        out.put("serverTime", System.currentTimeMillis());
        // The measured ticks per second over the last second (see OcServerEngineService#getTps).
        out.put("tps", ocServerEngineService.getTps());
        return ResponseEntity.ok(out);
    }

    public ResponseEntity<@Nullable OcServerChunkView> getChunk(long dimensionId, long x, long y) {
        try {
            return ResponseEntity.ok(ocServerEngineService.chunkView(dimensionId, x, y));
        } catch (@NonNull OcServerCommandRejected e) {
            return error(e);
        }
    }

    // The entities endpoint behind GET /public/oc/entities: x/y are world tile coordinates and
    // the answer is the containing chunk's complete row set — entities then buildings, the
    // periodic verification's authoritative id set (the engine service does the tile-to-chunk
    // floorDiv). Errors follow the shared contract.
    public ResponseEntity<@Nullable List<@NonNull OcInstanceView>> getEntities(long dimensionId, long x, long y) {
        try {
            return ResponseEntity.ok(ocServerEngineService.entitiesOfChunk(dimensionId, x, y));
        } catch (@NonNull OcServerCommandRejected e) {
            return error(e);
        }
    }

    // Returns the caller; the opening base provisioning already ran inside the player service's
    // currentPlayer resolution, so the private surface is playable by the time this answers.
    public ResponseEntity<@NonNull OcServerApiPlayer> getPlayer(@NonNull OcServerApiPlayer me) {
        return ResponseEntity.ok(me);
    }

    // The full instance projection behind GET /public/oc/entity?id= (the entity-changed ID
    // channel's pull side): the same wire shape an entity-update row used to carry, WITH the
    // four component detail slots. The id space is shared with buildings — a building id
    // resolves to its payload (width/height on the wire; the client's ingest routes rows by
    // that presence). 404 (description header) when the id is not live in the loaded world —
    // the client drops the fetch silently, the remove frames own deletion.
    public ResponseEntity<@Nullable OcInstanceView> getEntity(long entityId) {
        try {
            return ResponseEntity.ok(ocServerEngineService.entityViewById(entityId));
        } catch (@NonNull OcServerCommandRejected e) {
            return error(e);
        }
    }

    // The batch form behind GET /public/oc/entity?ids=a,b,c (comma separated api ids, at most
    // OcServerEngineService.ENTITY_VIEWS_BATCH_CAP): one row list of the same shape the
    // single-id form answers, read from the tick thread's last whole scan. Ids not live in the
    // loaded world are omitted (no 404 for the batch); only an oversized id list is rejected.
    public ResponseEntity<@Nullable List<@NonNull OcInstanceView>> getEntities(@NonNull String ids) {
        try {
            return ResponseEntity.ok(ocServerEngineService.entityViewsById(parseEntityIds(ids)));
        } catch (@NonNull OcServerCommandRejected e) {
            return error(e);
        }
    }

    // Splits the comma separated id list (blank tokens ignored); anything but a long is a 400.
    @NonNull
    private static List<@NonNull Long> parseEntityIds(@NonNull String ids) {
        var out = new ArrayList<@NonNull Long>();
        try {
            for (var token : ids.split(",", -1)) {
                if (token.isBlank())
                    continue;
                out.add(Long.parseLong(token.trim()));
            }
        } catch (@NonNull NumberFormatException e) {
            throw OcServerCommandRejected.badRequest("ids must be comma separated numbers");
        }
        return out;
    }

    // The player entity snapshot behind GET /private/oc/player/entity: the client's
    // jump-to-player camera data source. Errors follow the shared contract (status code plus
    // description header).
    public ResponseEntity<@Nullable OcServerApiPlayerEntity> getPlayerEntity(@NonNull OcServerApiPlayer me) {
        try {
            return ResponseEntity.ok(ocServerEngineService.playerEntityView(me.getId(),
                    me.getEntityId()));
        } catch (@NonNull OcServerCommandRejected e) {
            return error(e);
        }
    }

    // Every standing instruction the player claimed with INSTRUCTION_SET (in-memory ownership).
    public ResponseEntity<@NonNull List<@NonNull OcServerApiInstruction>> getInstructions(@NonNull OcServerApiPlayer me) {
        var out = new ArrayList<OcServerApiInstruction>();

        for (var doc : ocServerEngineService.getInstructionDao().findAll()) {
            var owner = ocServerEngineService.getInstructionOwners().get(doc.getName());

            if (owner != null && owner == me.getId())
                out.add(doc);
        }

        return ResponseEntity.ok(out);
    }

    // One owned entity's order queue snapshot: current order summary, progress, fraction, state
    // and the pending summaries — the client order UI's data source. Ownership follows the shared
    // command checks; errors carry the shared contract.
    public ResponseEntity<@Nullable Map<@NonNull String, @NonNull Object>> getOrders(@NonNull OcServerApiPlayer me, long entityId) {
        return getOrders(me, entityId, null);
    }

    // The same read for a component queue: entityId names the host (an entity, or the building
    // a factory/builder arm hangs off) and componentId the arm; a null componentId reads the
    // entity host's own queue.
    public ResponseEntity<@Nullable Map<@NonNull String, @NonNull Object>> getOrders(@NonNull OcServerApiPlayer me, long entityId,
            @Nullable Long componentId) {
        try {
            return ResponseEntity.ok(ocServerEngineService.orderSnapshot(me.getId(), entityId, componentId));
        } catch (@NonNull OcServerCommandRejected e) {
            return error(e);
        }
    }

    private <T> ResponseEntity<@Nullable T> error(@NonNull OcServerCommandRejected e) {
        return ResponseEntity.status(e.getStatus())
                .header("description", e.getMessage())
                .build();
    }

}
