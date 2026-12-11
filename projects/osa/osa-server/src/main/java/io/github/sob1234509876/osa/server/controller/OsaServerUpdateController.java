package io.github.sob1234509876.osa.server.controller;

import io.github.sob1234509876.osa.api.OsaApiStringUserSecurePair;
import io.github.sob1234509876.osa.server.service.OsaServerReadService;
import io.github.sob1234509876.osa.server.service.OsaServerUpdateService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Data
@NoArgsConstructor
@RequiredArgsConstructor
@RestController
public class OsaServerUpdateController {

    @NonNull
    private OsaServerReadService osaServerReadService;

    @NonNull
    private OsaServerUpdateService osaServerUpdateService;

    // The principal only guarantees the OSA user id string as its username, so every handler
    // looks the full user back up before the service touches password hashes or the id.
    @PostMapping("/private/osa/profile/update")
    public ResponseEntity<Void> updateProfile(@AuthenticationPrincipal @Nullable UserDetails user, @NonNull HttpServletRequest request, @RequestParam(value = "changeSensitiveField", required = false, defaultValue = "false") boolean changeSensitiveField, @NonNull OsaApiStringUserSecurePair nUser) {
        var id = osaServerReadService.currentUserId(user, request);

        if (id.isEmpty())
            return ResponseEntity.status(401)
                    .header("description", "No OSA identity on the request")
                    .build();

        var full = osaServerReadService.userById(id.get());

        if (full.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "User not found")
                    .build();

        return osaServerUpdateService.updateProfile(full.get(), changeSensitiveField, nUser);
    }

    @PostMapping("/private/osa/avatar/update")
    public ResponseEntity<Void> updateAvatar(@AuthenticationPrincipal @Nullable UserDetails user, @NonNull HttpServletRequest request, @ModelAttribute("avatar") @NonNull MultipartFile avatar) throws IOException {
        var id = osaServerReadService.currentUserId(user, request);

        if (id.isEmpty())
            return ResponseEntity.status(401)
                    .header("description", "No OSA identity on the request")
                    .build();

        var full = osaServerReadService.userById(id.get());

        if (full.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "User not found")
                    .build();

        return osaServerUpdateService.updateAvatar(full.get(), avatar);
    }

}
