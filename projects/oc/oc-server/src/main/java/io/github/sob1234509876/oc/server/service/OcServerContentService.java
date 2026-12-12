package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiEntityRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe;
import io.github.sob1234509876.oc.server.api.registry.OcRegistryEntry;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.io.IOException;
import java.net.URL;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

// The content surface behind GET /public/oc/registry and GET /public/oc/texture. Browsers cannot
// open the jar-resource URLs the content types carry on their HasTexture/HasIcon fields, so the
// server reads the bytes on their behalf: the registry lists the identity projection of every
// registered type per kind (entity/building entries with a textureUrl, item entries with an
// iconUrl, the three recipe registries as one plain listing), the texture endpoint streams the
// referenced bytes with a guessed media type. Texture reads answer from a per (kind, name) cache,
// because a jar URL's openStream is not free and the client re-fetches sprites often; the reader
// function is swappable so tests can count opens and feed canned bytes. Errors follow the shared
// contract: status code plus description header, no JSON body.
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerContentService {

    public static final String ENTITY_KIND = "entity";
    public static final String BUILDING_KIND = "building";
    public static final String ITEM_KIND = "item";
    public static final String RECIPE_KIND = "recipe";

    @NonNull
    private OcEngine engine;

    // (kind, name) → the bytes already read off the content URL.
    @NonNull
    private Map<@NonNull String, byte[]> textureCache = new ConcurrentHashMap<>();

    // The URL → bytes read; swappable for tests. The real reader wraps the checked IOException
    // in a RuntimeException (§5): the caller turns any read failure into the shared 404.
    @NonNull
    private Function<@NonNull URL, byte[]> textureReader = OcServerContentService::readUrl;

    private static byte[] readUrl(@NonNull URL url) {
        try {
            try (var stream = url.openStream()) {
                return stream.readAllBytes();
            }
        } catch (@NonNull IOException e) {
            throw new RuntimeException(e);
        }
    }

    // The registry listing behind GET /public/oc/registry?kind=...
    @NonNull
    public ResponseEntity<@NonNull List<@NonNull OcRegistryEntry>> registry(String kind) {
        try {
            return ResponseEntity.ok(registryEntries(kind));
        } catch (@NonNull OcServerCommandRejected e) {
            return error(e);
        }
    }

    // The texture bytes behind GET /public/oc/texture?kind=...&name=...
    @NonNull
    public ResponseEntity<@Nullable byte[]> texture(String kind, String name) {
        try {
            URL url = contentUrl(kind, name);

            if (url == null) {
                throw OcServerCommandRejected.notFound("Texture not found");
            }

            byte[] bytes;
            try {
                bytes = textureCache.computeIfAbsent(kind + "/" + name,
                        key -> textureReader.apply(url));
            } catch (@NonNull RuntimeException e) {
                // An unreadable content URL (placeholder host, removed resource) is a known
                // absence for the client, not a server fault — the shared 404 answers.
                throw OcServerCommandRejected.notFound("Texture not found");
            }
            return ResponseEntity.ok()
                    .contentType(mediaTypeOf(url))
                    .body(bytes);
        } catch (@NonNull OcServerCommandRejected e) {
            return error(e);
        }
    }

    @NonNull
    private List<@NonNull OcRegistryEntry> registryEntries(String kind) {
        var out = new ArrayList<@NonNull OcRegistryEntry>();

        if (ENTITY_KIND.equals(kind)) {
            for (OcEngineApiEntity entity : engine.registryOf(OcEngineApiEntity.class).values()) {
                var entry = entryOf(entity);
                if (entity.getTexture() != null) {
                    entry.setTextureUrl(texturePath(ENTITY_KIND, entity.getName()));
                }
                out.add(entry);
            }
        } else if (BUILDING_KIND.equals(kind)) {
            for (OcEngineApiBuilding building : engine.registryOf(OcEngineApiBuilding.class)
                    .values()) {
                var entry = entryOf(building);
                if (building.getTexture() != null) {
                    entry.setTextureUrl(texturePath(BUILDING_KIND, building.getName()));
                }
                out.add(entry);
            }
        } else if (ITEM_KIND.equals(kind)) {
            for (OcEngineApiItem item : engine.registryOf(OcEngineApiItem.class).values()) {
                var entry = entryOf(item);
                if (item.getIcon() != null) {
                    entry.setIconUrl(texturePath(ITEM_KIND, item.getName()));
                }
                out.add(entry);
            }
        } else if (RECIPE_KIND.equals(kind)) {
            // The three recipe families ride one listing: crafting, training and building
            // recipes share the identity projection, and the client splits them by its own
            // category sniffing.
            for (var recipe : engine.registryOf(OcEngineApiRecipe.class).values()) {
                out.add(entryOf(recipe));
            }
            for (var recipe : engine.registryOf(OcEngineApiEntityRecipe.class).values()) {
                out.add(entryOf(recipe));
            }
            for (var recipe : engine.registryOf(OcEngineApiBuildRecipe.class).values()) {
                out.add(entryOf(recipe));
            }
        } else {
            throw OcServerCommandRejected.badRequest("Unknown registry kind");
        }

        return out;
    }

    // The texture/icon URL of the named content type, by kind: entity and building read
    // HasTexture, item reads HasIcon. Plugins enrich the built-in registry entries in place, so
    // reading the registry value always yields the latest reference. null when the name is not
    // registered or the type carries no texture/icon of its own.
    @Nullable
    private URL contentUrl(@NonNull String kind, @NonNull String name) {
        if (ENTITY_KIND.equals(kind)) {
            var type = engine.registryOf(OcEngineApiEntity.class).get(name);
            return type == null ? null : type.getTexture();
        }
        if (BUILDING_KIND.equals(kind)) {
            var type = engine.registryOf(OcEngineApiBuilding.class).get(name);
            return type == null ? null : type.getTexture();
        }
        if (ITEM_KIND.equals(kind)) {
            var type = engine.registryOf(OcEngineApiItem.class).get(name);
            return type == null ? null : type.getIcon();
        }
        throw OcServerCommandRejected.badRequest("Unknown texture kind");
    }

    // SVG is the content plugins' texture format; every other file extension of the referenced
    // URL is guessed, with the octet stream fallback for names no table knows. The media type
    // rides the URL's file name, not the registry name (a content type "player" has no
    // extension — its player.svg does).
    @NonNull
    private MediaType mediaTypeOf(@NonNull URL url) {
        String path = url.getPath();
        int slash = path.lastIndexOf('/');
        String file = slash >= 0 ? path.substring(slash + 1) : path;
        if (file.endsWith(".svg")) {
            return MediaType.parseMediaType("image/svg+xml");
        }
        String guessed = file.isEmpty() ? null : URLConnection.guessContentTypeFromName(file);
        return MediaType.parseMediaType(guessed != null ? guessed : "application/octet-stream");
    }

    @NonNull
    private OcRegistryEntry entryOf(@NonNull OcEngineApiTypeAncestor type) {
        var entry = new OcRegistryEntry();
        entry.setName(type.getName());
        entry.setDescription(type.getDescription());
        entry.setCreationTime(type.getCreationTime());
        return entry;
    }

    // The relative texture path a registry entry carries; the client resolves it against its
    // request layer base url.
    @NonNull
    private String texturePath(@NonNull String kind, @NonNull String name) {
        return "/public/oc/texture?kind=" + kind + "&name=" + name;
    }

    private <T> ResponseEntity<@Nullable T> error(@NonNull OcServerCommandRejected e) {
        return ResponseEntity.status(e.getStatus())
                .header("description", e.getMessage())
                .build();
    }

}
