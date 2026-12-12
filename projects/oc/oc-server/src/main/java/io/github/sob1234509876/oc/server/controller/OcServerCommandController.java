package io.github.sob1234509876.oc.server.controller;

import io.github.sob1234509876.oc.server.api.command.OcServerApiCommand;
import io.github.sob1234509876.oc.server.service.OcServerCommandService;
import io.github.sob1234509876.oc.server.service.OcServerPlayerService;
import io.github.sob1234509876.osa.api.OsaApiUser;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@Data
@NoArgsConstructor
@RequiredArgsConstructor
@RestController
public class OcServerCommandController {

    @NonNull
    private OcServerCommandService ocServerCommandService;

    @NonNull
    private OcServerPlayerService ocServerPlayerService;

    // One player command: a JSON OcServerApiCommand body (Content-Type application/json, camelCase
    // fields bound straight onto the payload slots). The type decides which slots are required
    // (the engine service validates exactly-once semantics). id, playerId and createTime are
    // stamped server-side and the saved command echoes back on success; failures answer with the
    // shared description header contract.
    @PostMapping("/private/oc/command")
    public ResponseEntity<@Nullable OcServerApiCommand> command(@AuthenticationPrincipal @NonNull OsaApiUser me,
                                                @RequestBody @NonNull OcServerApiCommand command) {
        var player = ocServerPlayerService.currentPlayer(me);
        return ocServerCommandService.submit(player, command);
    }

}
