package io.github.sob1234509876.osa.server.controller;

import io.github.sob1234509876.osa.api.OsaApiDetailsUpdate;
import io.github.sob1234509876.osa.api.OsaApiEmailUpdate;
import io.github.sob1234509876.osa.api.OsaApiPasswordUpdate;
import io.github.sob1234509876.osa.api.OsaApiStringUserSecurePair;
import io.github.sob1234509876.osa.server.service.OsaServerReadService;
import io.github.sob1234509876.osa.server.service.OsaServerUpdateService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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
    public ResponseEntity<Void> updateProfile(@AuthenticationPrincipal @NonNull UserDetails user, @RequestParam(value = "changeSensitiveField", required = false, defaultValue = "false") boolean changeSensitiveField, @NonNull OsaApiStringUserSecurePair nUser) {
        var full = osaServerReadService.userById(user.getUsername());

        if (full.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "User not found")
                    .build();

        return osaServerUpdateService.updateProfile(full.get(), changeSensitiveField, nUser);
    }

    @PostMapping("/private/osa/avatar/update")
    public ResponseEntity<Void> updateAvatar(@AuthenticationPrincipal @NonNull UserDetails user, @ModelAttribute("avatar") @NonNull MultipartFile avatar) throws IOException {
        var full = osaServerReadService.userById(user.getUsername());

        if (full.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "User not found")
                    .build();

        return osaServerUpdateService.updateAvatar(full.get(), avatar);
    }

    @PostMapping("/private/osa/profile/update/bio")
    public ResponseEntity<Void> updateBio(@AuthenticationPrincipal @NonNull UserDetails user, @ModelAttribute("file") @NonNull MultipartFile file) throws IOException {
        var full = osaServerReadService.userById(user.getUsername());

        if (full.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "User not found")
                    .build();

        return osaServerUpdateService.updateBio(full.get(), file);
    }

    @PostMapping("/private/osa/profile/update/background")
    public ResponseEntity<Void> updateBackground(@AuthenticationPrincipal @NonNull UserDetails user, @ModelAttribute("file") @NonNull MultipartFile file) throws IOException {
        var full = osaServerReadService.userById(user.getUsername());

        if (full.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "User not found")
                    .build();

        return osaServerUpdateService.updateBackground(full.get(), file);
    }

    // The three JSON endpoints carry @RequestBody explicitly: the older profile/update binds
    // its pair through form field paths, these bind the DTO shapes from the JSON body.
    @PostMapping("/private/osa/profile/update/details")
    public ResponseEntity<Void> updateDetails(@AuthenticationPrincipal @NonNull UserDetails user, @RequestBody @NonNull OsaApiDetailsUpdate details) {
        var full = osaServerReadService.userById(user.getUsername());

        if (full.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "User not found")
                    .build();

        return osaServerUpdateService.updateDetails(full.get(), details);
    }

    @PostMapping("/private/osa/profile/update/email")
    public ResponseEntity<Void> updateEmail(@AuthenticationPrincipal @NonNull UserDetails user, @RequestBody @NonNull OsaApiEmailUpdate emailUpdate) {
        var full = osaServerReadService.userById(user.getUsername());

        if (full.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "User not found")
                    .build();

        return osaServerUpdateService.updateEmail(full.get(), emailUpdate);
    }

    @PostMapping("/private/osa/profile/update/password")
    public ResponseEntity<Void> updatePassword(@AuthenticationPrincipal @NonNull UserDetails user, @RequestBody @NonNull OsaApiPasswordUpdate passwordUpdate) {
        var full = osaServerReadService.userById(user.getUsername());

        if (full.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "User not found")
                    .build();

        return osaServerUpdateService.updatePassword(full.get(), passwordUpdate);
    }

}
