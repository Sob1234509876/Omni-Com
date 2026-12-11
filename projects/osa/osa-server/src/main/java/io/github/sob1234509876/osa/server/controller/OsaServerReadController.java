package io.github.sob1234509876.osa.server.controller;

import io.github.sob1234509876.osa.api.OsaApiUser;
import io.github.sob1234509876.osa.server.service.OsaServerReadService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Data
@NoArgsConstructor
@RequiredArgsConstructor
@RestController
public class OsaServerReadController {

    @NonNull
    private OsaServerReadService osaServerReadService;

    @GetMapping("/public/osa/profile")
    public ResponseEntity<@Nullable OsaApiUser> getProfile(@ModelAttribute("id") long id) {
        return osaServerReadService.getProfile(id);
    }

    @GetMapping("/public/osa/avatar")
    public ResponseEntity<@Nullable Resource> getAvatar(@ModelAttribute("id") long id) {
        return osaServerReadService.getAvatar(id);
    }

    @GetMapping("/public/osa/profile/bio")
    public ResponseEntity<@Nullable Resource> getBio(@ModelAttribute("id") long id) {
        return osaServerReadService.getBio(id);
    }

    @GetMapping("/public/osa/profile/background")
    public ResponseEntity<@Nullable Resource> getBackground(@ModelAttribute("id") long id) {
        return osaServerReadService.getBackground(id);
    }

    @GetMapping("/public/osa/user/search")
    public ResponseEntity<@NonNull List<@NonNull OsaApiUser>> search(@ModelAttribute("username") @NonNull String username) {
        return osaServerReadService.searchByUsername(username);
    }

    @GetMapping("/private/osa/whoami")
    public ResponseEntity<@Nullable OsaApiUser> whoami(@AuthenticationPrincipal @NonNull UserDetails user) {
        return osaServerReadService.whoami(user);
    }

}
