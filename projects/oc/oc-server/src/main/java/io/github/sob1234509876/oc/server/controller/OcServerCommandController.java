package io.github.sob1234509876.oc.server.controller;

import io.github.sob1234509876.oc.server.api.command.OcApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcApiCommandType;
import io.github.sob1234509876.oc.server.api.player.OcApiPlayer;
import io.github.sob1234509876.oc.server.service.OcServerCommandService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@Data
@NoArgsConstructor
@RequiredArgsConstructor
@RestController
public class OcServerCommandController {

    @NonNull
    private OcServerCommandService ocServerCommandService;

    /**
     * One player command. The form fields align with the {@link OcApiCommand} payload slots; the
     * type decides which slots are required (the engine service validates exactly-once semantics).
     * {@code id}, {@code playerId} and {@code createTime} are stamped server-side and the saved
     * command echoes back on success; failures answer with the shared description header contract.
     */
    @PostMapping("/private/command")
    @Nullable
    public ResponseEntity<OcApiCommand> command(@AuthenticationPrincipal @NonNull OcApiPlayer me,
                                                @RequestParam("type") @NonNull OcApiCommandType type,
                                                @RequestParam(value = "entityId", required = false) Long entityId,
                                                @RequestParam(value = "componentId", required = false) Long componentId,
                                                @RequestParam(value = "sourceInventoryId", required = false) Long sourceInventoryId,
                                                @RequestParam(value = "targetInventoryId", required = false) Long targetInventoryId,
                                                @RequestParam(value = "recipeName", required = false) String recipeName,
                                                @RequestParam(value = "amount", required = false) String amount,
                                                @RequestParam(value = "dimensionId", required = false) Long dimensionId,
                                                @RequestParam(value = "x", required = false) Double x,
                                                @RequestParam(value = "y", required = false) Double y,
                                                @RequestParam(value = "instructionName", required = false) String instructionName,
                                                @RequestParam(value = "instructionMode", required = false) String instructionMode,
                                                @RequestParam(value = "itemTags", required = false) List<String> itemTags) {
        return ocServerCommandService.submit(me, type, entityId, componentId, sourceInventoryId,
                targetInventoryId, recipeName, amount, dimensionId, x, y, instructionName,
                instructionMode, itemTags);
    }

}
