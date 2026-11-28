package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.server.api.entity.OcApiEntity;
import io.github.sob1234509876.oc.server.api.instruction.OcApiInstruction;
import io.github.sob1234509876.oc.server.api.player.OcApiPlayer;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The read side the controllers delegate to: world bootstrap, chunk views, chunk entities, the
 * private player endpoint (which also stages avatar provisioning) and the player's instructions.
 * Errors follow the shared contract: status code plus {@code description} header, no JSON body.
 */
@Slf4j
@Data
@NoArgsConstructor
@RequiredArgsConstructor
@Service
public class OcServerReadService {

    @NonNull
    private OcServerEngineService ocServerEngineService;

    @NonNull
    public ResponseEntity<Map<@NonNull String, @NonNull Object>> bootstrap() {
        return ResponseEntity.ok(ocServerEngineService.bootstrap());
    }

    @NonNull
    public ResponseEntity<OcServerChunkView> getChunk(long dimensionId, long x, long y) {
        try {
            return ResponseEntity.ok(ocServerEngineService.chunkView(dimensionId, x, y));
        } catch (@NonNull OcServerCommandRejected e) {
            return error(e);
        }
    }

    @NonNull
    public ResponseEntity<List<@NonNull OcApiEntity>> getEntities(long dimensionId, long x, long y) {
        try {
            return ResponseEntity.ok(ocServerEngineService.entitiesOfChunk(dimensionId, x, y));
        } catch (@NonNull OcServerCommandRejected e) {
            return error(e);
        }
    }

    /** Returns the caller and stages the avatar spawn so the private surface is playable at once. */
    @NonNull
    public ResponseEntity<OcApiPlayer> getPlayer(@NonNull OcApiPlayer me) {
        ocServerEngineService.ensureAvatar(me.getId());
        return ResponseEntity.ok(me);
    }

    /** Every standing instruction the player claimed with INSTRUCTION_SET (in-memory ownership). */
    @NonNull
    public ResponseEntity<List<@NonNull OcApiInstruction>> getInstructions(@NonNull OcApiPlayer me) {
        var out = new ArrayList<OcApiInstruction>();

        for (var doc : ocServerEngineService.getInstructionDao().findAll()) {
            var owner = ocServerEngineService.getInstructionOwners().get(doc.getName());

            if (owner != null && owner == me.getId())
                out.add(doc);
        }

        return ResponseEntity.ok(out);
    }

    private <T> ResponseEntity<T> error(@NonNull OcServerCommandRejected e) {
        return ResponseEntity.status(e.getStatus())
                .header("description", e.getMessage())
                .build();
    }

}
