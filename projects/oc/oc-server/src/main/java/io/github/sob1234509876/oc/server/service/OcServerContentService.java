package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiBullet;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTile;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortal;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemStack;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiEntityRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe;
import io.github.sob1234509876.oc.engine.sim.OcEngineCombatSystem;
import io.github.sob1234509876.oc.server.api.registry.OcRegistryEntry;
import io.github.sob1234509876.oc.server.api.registry.OcRegistryInput;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

// The content surface behind GET /public/oc/registry and GET /public/oc/texture. Browsers cannot
// open the jar-resource URLs the content types carry on their HasTexture/HasIcon fields, so the
// server reads the bytes on their behalf: the registry lists the identity projection of every
// registered type per kind (entity/building entries with a textureUrl, item entries with an
// iconUrl, the three recipe registries as one plain listing), the texture endpoint streams the
// referenced bytes with a guessed media type (entity/building/item/portal/tile plus the turret
// kind, which serves a turret type's own texture for the registry's turretTextureUrl links, and
// the bullet kind, which serves in-flight projectiles' own textures).
// Texture reads answer from a per (kind, name) cache, because a jar URL's openStream is not free
// and the client re-fetches sprites often; the reader function is swappable so tests can count
// opens and feed canned bytes. Errors follow the shared contract: status code plus description
// header, no JSON body.
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerContentService {

    public static final String ENTITY_KIND = "entity";
    public static final String BUILDING_KIND = "building";
    public static final String ITEM_KIND = "item";
    public static final String RECIPE_KIND = "recipe";
    public static final String PORTAL_KIND = "portal";
    // Tiles ride their own listing so the client can find a tile type's texture: the chunk view
    // carries one fixed colour per palette entry, and a map that wants "the colour of the tile's
    // texture" needs the texture address the view does not carry.
    public static final String TILE_KIND = "tile";
    // Turret types live in their own registry (OcEngineApiTurret), not under entity/building,
    // yet the registry's turretTextureUrl links must be fetchable by the client: the texture
    // endpoint reads them through this kind. Deliberately no registry listing rides it.
    public static final String TURRET_KIND = "turret";
    // Bullet types live in their own registry (OcEngineApiBullet), not under entity/building;
    // the client renders flying projectiles from the bullets frame's typeName and needs the
    // type's texture address, so this kind lists them and serves their textures.
    public static final String BULLET_KIND = "bullet";

    // The language answered when a request names none: the client's default locale, so an
    // unparameterized call sees the same text a zh-CN browser would.
    public static final String DEFAULT_LANGUAGE = "zh-CN";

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

    // The registry listing behind GET /public/oc/registry?kind=...&lang=... The entry's name
    // stays the registration name (the type's nameKey, which is what the client's capability
    // sniffing and the snapshot typeName match against); displayName and description are the
    // lang pack's rendering of nameKey/descriptionKey under the requested language, falling
    // back to the key itself when the pack does not know it.
    @NonNull
    public ResponseEntity<@NonNull List<@NonNull OcRegistryEntry>> registry(String kind,
            String lang) {
        try {
            return ResponseEntity.ok(registryEntries(kind, languageBundle(lang)));
        } catch (@NonNull OcServerCommandRejected e) {
            return error(e);
        }
    }

    // The merged key -> display text map behind GET /public/oc/i18n?lang=...: every registered
    // language pack answering for the code, registration order, later keys overriding earlier.
    // A language no pack answers for is the shared 404 ("Language pack not found", description
    // header per the error contract). An empty projection can only mean no pack - registered
    // packs always carry at least one key - so the emptiness check doubles as the presence one.
    @NonNull
    public ResponseEntity<@NonNull Map<@NonNull String, @NonNull String>> i18n(String lang) {
        try {
            var bundle = languageBundle(lang);
            if (bundle.isEmpty()) {
                throw OcServerCommandRejected.notFound("Language pack not found");
            }
            var out = new LinkedHashMap<@NonNull String, @NonNull String>();
            for (var key : bundle.stringPropertyNames()) {
                out.put(key, bundle.getProperty(key));
            }
            return ResponseEntity.ok(out);
        } catch (@NonNull OcServerCommandRejected e) {
            return error(e);
        }
    }

    // The absent lang parameter folds to DEFAULT_LANGUAGE; the merged projection of every pack
    // registered for the resolved code.
    @NonNull
    private Properties languageBundle(String lang) {
        return engine.i18nRegistry().mergedBundle(lang == null ? DEFAULT_LANGUAGE : lang);
    }

    // One key resolution against the language bundle: the pack's text, or the key itself when
    // no pack entry answers for it (unknown or untranslated key).
    @NonNull
    private String resolve(@NonNull Properties bundle, @NonNull String key) {
        var text = bundle.getProperty(key);
        return text != null ? text : key;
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
    private List<@NonNull OcRegistryEntry> registryEntries(String kind,
            @NonNull Properties languageBundle) {
        var out = new ArrayList<@NonNull OcRegistryEntry>();

        if (ENTITY_KIND.equals(kind)) {
            for (OcEngineApiEntity entity : engine.registryOf(OcEngineApiEntity.class).values()) {
                var entry = entryOf(entity, languageBundle);
                // The movement kinematics ride entity entries only (tiles per tick, the units
                // OcEngineMovementSystem integrates): the client's movement prediction replays
                // the server's model from them, and building/item/recipe/portal kinds have no
                // movement to predict.
                entry.setMaxSpeed(entity.getMaxSpeed());
                entry.setAccelerationSpeed(entity.getAccelerationSpeed());
                entry.setDecelerationSpeed(entity.getDecelerationSpeed());
                entry.setRotationSpeed(entity.getRotationSpeed());
                entry.setTurretRange(turretRange(entity.getTurrets()));
                entry.setTurretTextureUrl(turretTexturePath(entity.getTurrets()));
                if (entity.getTexture() != null) {
                    entry.setTextureUrl(texturePath(ENTITY_KIND, entity.getNameKey()));
                }
                out.add(entry);
            }
        } else if (BUILDING_KIND.equals(kind)) {
            for (OcEngineApiBuilding building : engine.registryOf(OcEngineApiBuilding.class)
                    .values()) {
                var entry = entryOf(building, languageBundle);
                entry.setFootprint(footprintOf(building));
                // Always sent, empty list included: an empty tilesCanBeOn means no ground
                // constraint, so the client can tell "any ground" from "older server".
                entry.setTilesCanBeOn(tilesCanBeOnOf(building));
                entry.setTurretRange(turretRange(building.getTurrets()));
                entry.setTurretTextureUrl(turretTexturePath(building.getTurrets()));
                if (building.getTexture() != null) {
                    entry.setTextureUrl(texturePath(BUILDING_KIND, building.getNameKey()));
                }
                out.add(entry);
            }
        } else if (ITEM_KIND.equals(kind)) {
            for (OcEngineApiItem item : engine.registryOf(OcEngineApiItem.class).values()) {
                var entry = entryOf(item, languageBundle);
                if (item.getIcon() != null) {
                    entry.setIconUrl(texturePath(ITEM_KIND, item.getNameKey()));
                }
                out.add(entry);
            }
        } else if (PORTAL_KIND.equals(kind)) {
            // Portals ride their own listing: the ground marker is drawn from the type's texture.
            for (OcEngineApiPortal portal : engine.registryOf(OcEngineApiPortal.class).values()) {
                var entry = entryOf(portal, languageBundle);
                if (portal.getTexture() != null) {
                    entry.setTextureUrl(texturePath(PORTAL_KIND, portal.getNameKey()));
                }
                out.add(entry);
            }
        } else if (TILE_KIND.equals(kind)) {
            // Tiles: one entry per registered tile type, with the type's texture when it has one
            // (the client averages that texture down to the tile's map colour).
            for (OcEngineApiTile tile : engine.registryOf(OcEngineApiTile.class).values()) {
                var entry = entryOf(tile, languageBundle);
                if (tile.getTexture() != null) {
                    entry.setTextureUrl(texturePath(TILE_KIND, tile.getNameKey()));
                }
                out.add(entry);
            }
        } else if (BULLET_KIND.equals(kind)) {
            // Bullets: the client renders in-flight projectiles from the bullets frame's typeName
            // and resolves the sprite through this listing (types without a texture fall back to
            // the client's small projectile marker).
            for (OcEngineApiBullet bullet : engine.registryOf(OcEngineApiBullet.class).values()) {
                var entry = entryOf(bullet, languageBundle);
                if (bullet.getTexture() != null) {
                    entry.setTextureUrl(texturePath(BULLET_KIND, bullet.getNameKey()));
                }
                out.add(entry);
            }
        } else if (RECIPE_KIND.equals(kind)) {
            // The three recipe families ride one listing, each stamped with its family tag —
            // the client's picker filter exact-matches on it (the old "client sniffs the
            // category" comment described a field the server never sent, so every untagged
            // recipe leaked into every picker).
            for (var recipe : engine.registryOf(OcEngineApiRecipe.class).values()) {
                var entry = entryOf(recipe, languageBundle);
                entry.setCategory("produce");
                entry.setInputs(inputsOf(recipe.getInput()));
                entry.setRecipeUsers(usersOf(recipe.getRecipeUsers()));
                out.add(entry);
            }
            for (var recipe : engine.registryOf(OcEngineApiEntityRecipe.class).values()) {
                var entry = entryOf(recipe, languageBundle);
                entry.setCategory("train");
                entry.setInputs(inputsOf(recipe.getInput()));
                entry.setRecipeUsers(usersOf(recipe.getRecipeUsers()));
                out.add(entry);
            }
            for (var recipe : engine.registryOf(OcEngineApiBuildRecipe.class).values()) {
                var entry = entryOf(recipe, languageBundle);
                entry.setCategory("build");
                entry.setInputs(inputsOf(recipe.getInput()));
                entry.setRecipeUsers(usersOf(recipe.getRecipeUsers()));
                // The build preview data rides the recipe entry as well as the building entry:
                // a client that only holds the recipe it is placing can still draw the footprint
                // and the per-cell ground check the build gate will apply.
                var output = recipe.getOutput();
                entry.setOutput(output.getNameKey());
                entry.setFootprint(footprintOf(output));
                entry.setTilesCanBeOn(tilesCanBeOnOf(output));
                out.add(entry);
            }
        } else {
            throw OcServerCommandRejected.badRequest("Unknown registry kind");
        }

        return out;
    }

    // The recipe's declared users as registry keys (factory type keys for produce/train, builder
    // arm type keys for build): the client offers a recipe only to the factories listing it, and
    // the TRAIN/PRODUCE commands refuse a factory the recipe does not name.
    @NonNull
    private static List<@NonNull String> usersOf(
            @NonNull Iterable<? extends @NonNull OcEngineApiTypeAncestor> users) {
        var out = new ArrayList<@NonNull String>();
        for (var user : users) {
            out.add(user.getNameKey());
        }
        return out;
    }

    // The recipe's input rows for the registry projection: item registry key plus the exact
    // decimal amount string (the spelling the transfer commands carry).
    @NonNull
    private List<@NonNull OcRegistryInput> inputsOf(
            @NonNull Iterable<OcEngineApiItemStack> input) {
        var out = new ArrayList<OcRegistryInput>();
        for (var stack : input) {
            out.add(new OcRegistryInput(
                    stack.getType().getNameKey(),
                    OcServerEngineService.decimal(stack.getAmount().get().orElseThrow())));
        }
        return out;
    }

    // The texture/icon URL of the named content type, by kind: entity and building read
    // HasTexture, item reads HasIcon. Plugins enrich the built-in registry entries in place, so
    // reading the registry value always yields the latest reference. null when the name is not
    // registered or the type carries no texture/icon of its own.
    @Nullable
    private URL contentUrl(@NonNull String kind, @NonNull String name) {
        switch (kind) {
            case ENTITY_KIND -> {
                var type = engine.registryOf(OcEngineApiEntity.class).get(name);
                return type == null ? null : type.getTexture();
            }
            case BUILDING_KIND -> {
                var type = engine.registryOf(OcEngineApiBuilding.class).get(name);
                return type == null ? null : type.getTexture();
            }
            case ITEM_KIND -> {
                var type = engine.registryOf(OcEngineApiItem.class).get(name);
                return type == null ? null : type.getIcon();
            }
            case PORTAL_KIND -> {
                var type = engine.registryOf(OcEngineApiPortal.class).get(name);
                return type == null ? null : type.getTexture();
            }
            case TILE_KIND -> {
                var type = engine.registryOf(OcEngineApiTile.class).get(name);
                return type == null ? null : type.getTexture();
            }
            case TURRET_KIND -> {
                var type = engine.registryOf(OcEngineApiTurret.class).get(name);
                return type == null ? null : type.getTexture();
            }
            case BULLET_KIND -> {
                var type = engine.registryOf(OcEngineApiBullet.class).get(name);
                return type == null ? null : type.getTexture();
            }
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

    // The weapon range of a turret-carrying type, in tiles: the largest bullet lifespan x speed
    // over its turrets — the very range OcEngineCombatSystem derives for target acquisition
    // (nearestInRange). Null without a turret or when the turrets reach nothing (a zero lifespan
    // or speed), so the client draws no circle.
    @Nullable
    private static Double turretRange(@NonNull Iterable<? extends @NonNull OcEngineApiTurret> turrets) {
        Double range = null;
        for (var turret : turrets) {
            double reach = OcEngineCombatSystem.rangeOf(turret);
            if (reach > 0d && (range == null || reach > range))
                range = reach;
        }
        return range;
    }

    // The turret layer's texture link of a turret-carrying type: the first turret's texture
    // (the same turret the snapshot's turretRotation tracks) as a kind=turret path. Null when
    // the type mounts no turret or its first turret carries no texture of its own, so the
    // client keeps its vector turret fallback.
    @Nullable
    private String turretTexturePath(
            @NonNull Iterable<? extends @NonNull OcEngineApiTurret> turrets) {
        var iterator = turrets.iterator();
        if (!iterator.hasNext()) {
            return null;
        }
        var turret = iterator.next();
        return turret.getTexture() == null
                ? null
                : texturePath(TURRET_KIND, turret.getNameKey());
    }

    @NonNull
    private OcRegistryEntry entryOf(@NonNull OcEngineApiTypeAncestor type,
            @NonNull Properties languageBundle) {
        var entry = new OcRegistryEntry();
        entry.setName(type.getNameKey());
        entry.setDisplayName(resolve(languageBundle, type.getNameKey()));
        entry.setDescription(resolve(languageBundle, type.getDescriptionKey()));
        entry.setCreationTime(type.getCreationTime());
        return entry;
    }

    // The tile rectangle a building occupies, as the build preview's footprint object.
    @NonNull
    private static OcRegistryEntry.Footprint footprintOf(@NonNull OcEngineApiBuilding building) {
        return new OcRegistryEntry.Footprint(building.getWidth(), building.getHeight());
    }

    // The building's allowed ground as tile-tag name keys, in the type's list order (empty when
    // the type carries no terrain bound — any ground).
    @NonNull
    private static List<@NonNull String> tilesCanBeOnOf(@NonNull OcEngineApiBuilding building) {
        var out = new ArrayList<@NonNull String>();
        for (var tag : building.getTilesCanBeOn()) {
            out.add(tag.getNameKey());
        }
        return out;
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
