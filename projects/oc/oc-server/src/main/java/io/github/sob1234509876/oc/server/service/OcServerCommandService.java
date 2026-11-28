package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.server.api.command.OcApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcApiCommandDao;
import io.github.sob1234509876.oc.server.api.command.OcApiCommandType;
import io.github.sob1234509876.oc.server.api.player.OcApiPlayer;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The command side the controller delegates to: stamps {@code id}/{@code playerId}/
 * {@code createTime} server-side, archives the command, hands it to the engine service and maps a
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

    @Nullable
    public ResponseEntity<OcApiCommand> submit(@NonNull OcApiPlayer me, @NonNull OcApiCommandType type,
            Long entityId, Long componentId, Long sourceInventoryId, Long targetInventoryId,
            String recipeName, String amount, Long dimensionId, Double x, Double y,
            String instructionName, String instructionMode, List<String> itemTags) {
        var command = new OcApiCommand();

        command.setId(commandIds.incrementAndGet());
        command.setPlayerId(me.getId());
        command.setType(type);
        command.setCreateTime(System.currentTimeMillis());
        command.setEntityId(entityId);
        command.setComponentId(componentId);
        command.setSourceInventoryId(sourceInventoryId);
        command.setTargetInventoryId(targetInventoryId);
        command.setRecipeName(recipeName);
        command.setAmount(amount);
        command.setDimensionId(dimensionId);
        command.setX(x);
        command.setY(y);
        command.setInstructionName(instructionName);
        command.setInstructionMode(instructionMode);
        command.setItemTags(itemTags);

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
