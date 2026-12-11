package io.github.sob1234509876.osa.server.controller;

import io.github.sob1234509876.osa.server.service.OsaServerDeleteService;
import io.github.sob1234509876.osa.server.service.OsaServerReadService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RestController;

@Data
@NoArgsConstructor
@RequiredArgsConstructor
@RestController
public class OsaServerDeleteController {

    @NonNull
    private OsaServerReadService osaServerReadService;

    @NonNull
    private OsaServerDeleteService osaServerDeleteService;

    // The principal only guarantees the OSA user id string as its username, so every handler
    // looks the full user back up before the service touches password hashes or the id.
    @DeleteMapping("/private/osa/profile/delete")
    public ResponseEntity<Void> deleteProfile(@AuthenticationPrincipal @NonNull UserDetails user, @ModelAttribute("password") @NonNull String password) {
        var full = osaServerReadService.userById(user.getUsername());

        if (full.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "User not found")
                    .build();

        return osaServerDeleteService.deleteProfile(full.get(), password);
    }

    @DeleteMapping("/private/osa/avatar/delete")
    public ResponseEntity<Void> deleteAvatar(@AuthenticationPrincipal @NonNull UserDetails user) {
        var full = osaServerReadService.userById(user.getUsername());

        if (full.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "User not found")
                    .build();

        return osaServerDeleteService.deleteAvatar(full.get());
    }

    @DeleteMapping("/private/osa/profile/delete/background")
    public ResponseEntity<Void> deleteBackground(@AuthenticationPrincipal @NonNull UserDetails user) {
        var full = osaServerReadService.userById(user.getUsername());

        if (full.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "User not found")
                    .build();

        return osaServerDeleteService.deleteBackground(full.get());
    }

    @DeleteMapping("/private/osa/profile/delete/bio")
    public ResponseEntity<Void> deleteBio(@AuthenticationPrincipal @NonNull UserDetails user) {
        var full = osaServerReadService.userById(user.getUsername());

        if (full.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "User not found")
                    .build();

        return osaServerDeleteService.deleteBio(full.get());
    }

}
