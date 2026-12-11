package io.github.sob1234509876.osa.server.controller;

import io.github.sob1234509876.osa.api.OsaApiUser;
import io.github.sob1234509876.osa.server.service.OsaServerLoginService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@Data
@NoArgsConstructor
@RequiredArgsConstructor
@RestController
public class OsaServerLoginController {

    @NonNull
    private OsaServerLoginService osaServerLoginService;

    @PostMapping("/anonymous/osa/login")
    public ResponseEntity<@Nullable String> login(@NonNull OsaApiUser user) {
        return osaServerLoginService.login(user);
    }

}
