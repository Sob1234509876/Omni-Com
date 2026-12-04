package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.server.api.command.OcApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcApiCommandDao;
import io.github.sob1234509876.oc.server.api.player.OcApiPlayer;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicLong;

/**
 * The command side the controller delegates to: stamps {@code id}/{@code playerId}/
 * {@code createTime} server-side (the JSON body may carry client copies, they are overwritten),
 * archives the command, hands it to the engine service and maps a
 * {@link OcServerCommandRejected} to the shared error contract (status code + description header).
 */
@Slf4j
@Data
@NoArgsConstructor
@RequiredArgsConstructor
@Service
public class OcServerCommandService {

    /** Command id seed far above any plausible restart of a previous id space. */
    private final AtomicLong commandIds = new AtomicLong(System.currentTimeMillis());

    @NonNull
    private OcServerEngineService ocServerEngineService;

    @NonNull
    private OcApiCommandDao commandDao;

    /**
     * Validates and translates one JSON-bound command, then hands it to the engine (order offer
     * into an instance queue, staged task or instruction). Throws
     * {@link OcServerCommandRejected} when the payload does not satisfy the type's exactly-one
     * slots or an ownership check fails.
     */
    public ResponseEntity<@Nullable OcApiCommand> submit(@NonNull OcApiPlayer me, @NonNull OcApiCommand command) {
        if (command.getType() == null)
            return ResponseEntity.status(400)
                    .header("description", "type is required")
                    .build();

        command.setId(commandIds.incrementAndGet());
        command.setPlayerId(me.getId());
        command.setCreateTime(System.currentTimeMillis());

        commandDao.save(command);

        try {
            ocServerEngineService.submitCommand(command);
        } catch (@NonNull OcServerCommandRejected e) {
            log.info("Rejected command {} of player {}: {}", command.getId(), me.getId(), e.getMessage());
            return ResponseEntity.status(e.getStatus())
                    .header("description", e.getMessage())
                    .build();
        }

        return ResponseEntity.ok(command);
    }

}
