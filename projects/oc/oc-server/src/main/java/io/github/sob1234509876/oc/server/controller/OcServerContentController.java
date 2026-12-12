package io.github.sob1234509876.oc.server.controller;

import io.github.sob1234509876.oc.server.api.registry.OcRegistryEntry;
import io.github.sob1234509876.oc.server.service.OcServerContentService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

// The public content surface: the per-kind registry listing (identity projection, the language
// resolved display texts and the optional texture/icon links), the texture byte stream those
// links point at and the merged language pack projection. All are public — sprite and icon
// data dress the world every anonymous map view renders.
@Data
@NoArgsConstructor
@RequiredArgsConstructor
@RestController
public class OcServerContentController {

    @NonNull
    private OcServerContentService ocServerContentService;

    // One kind's registry entries: kind=item|entity|building|recipe; an unknown kind answers
    // the shared 400 contract (description header). lang selects the language the display
    // texts resolve under; absent means the service default (zh-CN).
    @GetMapping("/public/oc/registry")
    public ResponseEntity<@NonNull List<@NonNull OcRegistryEntry>> registry(
            @RequestParam("kind") String kind,
            @RequestParam(value = "lang", required = false) String lang) {
        return ocServerContentService.registry(kind, lang);
    }

    // The merged key → display text map of the language packs registered for lang. Absent lang
    // answers the service default; a language no pack answers for is the shared 404 ("Language
    // pack not found", description header).
    @GetMapping("/public/oc/i18n")
    public ResponseEntity<@NonNull Map<@NonNull String, @NonNull String>> i18n(
            @RequestParam(value = "lang", required = false) String lang) {
        return ocServerContentService.i18n(lang);
    }

    // The content texture/icon bytes a registry entry's textureUrl/iconUrl resolves to: kind
    // selects the registry, name the type (its registration name). 404 (description header)
    // when the name is unknown, the type carries no texture/icon, or the referenced URL cannot
    // be read.
    @GetMapping("/public/oc/texture")
    public ResponseEntity<@Nullable byte[]> texture(@RequestParam("kind") String kind,
            @RequestParam("name") String name) {
        return ocServerContentService.texture(kind, name);
    }

}
