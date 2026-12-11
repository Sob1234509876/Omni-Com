package io.github.sob1234509876.osa.server.controller;

import io.github.sob1234509876.osa.server.service.OsaServerWellKnownService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@Data
@NoArgsConstructor
@RequiredArgsConstructor
@RestController
public class OsaServerWellKnownController {

    @NonNull
    private OsaServerWellKnownService osaServerWellKnownService;

    // Exception to the /[scope]/[service]/[endpoint] scheme: /.well-known/jwks.json is the
    // protocol-standard discovery path (no collision risk), so it carries no "osa" segment.
    @GetMapping("/.well-known/jwks.json")
    public ResponseEntity<@NonNull String> jwks() {
        return osaServerWellKnownService.jwks();
    }

}
