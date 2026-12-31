package io.github.sob1234509876.oc.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineTileTag;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret;
import io.github.sob1234509876.oc.server.api.registry.OcRegistryEntry;
import io.github.sob1234509876.oc.server.service.OcServerContentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.MediaType;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The public content surface: the per-kind registry listing (with the lang resolved display
// texts and the textureUrl/iconUrl links the client's sprite layer consumes), the texture byte
// stream behind those links (including the (kind, name) cache behaviour) and the merged i18n
// projection endpoint. One endpoint behaviour group per @Test.
class OcServerContentEndpointsTest {

    // The production content keys this test pins the turret layer contract with. The server
    // test fixture ships no combat content, so minimal production-shaped tank / turret-post
    // types are registered per test (the same way OcServerWireContractTest builds its turret
    // range fixture).
    private static final String TANK_ENTITY_KEY = "oc.testplugin.entity.tank";
    private static final String TURRET_POST_BUILDING_KEY = "oc.testplugin.building.turret-post";
    private static final String TANK_CANNON_TURRET_KEY = "oc.testplugin.turret.tank-cannon";
    private static final String POST_CANNON_TURRET_KEY = "oc.testplugin.turret.post-cannon";

    @Test
    @DisplayName("registry entity 条目：name 保持注册名（nameKey），displayName/description 按 lang 解析")
    void entityRegistryEntriesCarryTextureUrl() throws Exception {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerContentService(fx.engine);
        var player = (OcEngineEntity) fx.engine.registryOf(OcEngineApiEntity.class)
                .get(OcServerTestContent.PLAYER_ENTITY_KEY);
        player.setTexture(URI.create("http://textures.test/player.svg").toURL());

        var body = service.registry("entity", null).getBody();

        assertNotNull(body);
        assertFalse(body.isEmpty(), "the entity registry lists the registered types");
        var entry = body.stream()
                .filter(candidate -> candidate.getName().equals(OcServerTestContent.PLAYER_ENTITY_KEY))
                .findFirst().orElseThrow();
        assertEquals("/public/oc/texture?kind=entity&name=" + OcServerTestContent.PLAYER_ENTITY_KEY,
                entry.getTextureUrl(),
                "the link is the relative texture path the client resolves against its base url");
        assertNull(entry.getIconUrl(), "entity entries carry no icon link");
        // Default lang (zh-CN): the fixture plugin pack overrides the player's display name,
        // while its description key stays unresolved and falls back to the key itself.
        assertEquals(OcServerTestContent.TestContentZhBundle.PLAYER_DISPLAY_NAME,
                entry.getDisplayName(), "the zh-CN pack rendering of the name key");
        assertEquals(OcEngine.PLAYER_ENTITY_KEY + ".description", entry.getDescription(),
                "an unresolved description key answers as itself");
        // The registration name never becomes display text: the client's capability sniffing
        // and the snapshot typeName match on it.
        assertEquals(OcServerTestContent.PLAYER_ENTITY_KEY, entry.getName());
        assertTrue(body.stream()
                        .filter(candidate -> !candidate.getName().equals(OcServerTestContent.PLAYER_ENTITY_KEY))
                        .allMatch(candidate -> candidate.getTextureUrl() == null
                                && candidate.getIconUrl() == null),
                "a type without a texture answers no link instead of a dead one");
    }

    @Test
    @DisplayName("registry entity 条目携带运动学参数（maxSpeed/accel/decel 取自类型）；非 entity kind 不带")
    void entityRegistryEntriesCarryKinematics() {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerContentService(fx.engine);
        var player = (OcEngineEntity) fx.engine.registryOf(OcEngineApiEntity.class)
                .get(OcServerTestContent.PLAYER_ENTITY_KEY);
        player.setMaxSpeed(1.0d);
        player.setAccelerationSpeed(1.0d);
        player.setDecelerationSpeed(1.0d);
        player.setRotationSpeed(1.0d);

        var entities = service.registry("entity", null).getBody();
        assertNotNull(entities);
        var entry = entities.stream()
                .filter(candidate -> candidate.getName().equals(OcServerTestContent.PLAYER_ENTITY_KEY))
                .findFirst().orElseThrow();
        assertEquals(player.getMaxSpeed(), entry.getMaxSpeed(),
                "the entry carries the type's max speed (tiles per tick)");
        assertEquals(player.getAccelerationSpeed(), entry.getAccelerationSpeed());
        assertEquals(player.getDecelerationSpeed(), entry.getDecelerationSpeed());
        assertEquals(player.getRotationSpeed(), entry.getRotationSpeed(),
                "the entry carries the type's turning rate (circles per tick)");
        assertTrue(entities.stream().allMatch(candidate -> candidate.getMaxSpeed() != null
                        && candidate.getAccelerationSpeed() != null
                        && candidate.getDecelerationSpeed() != null
                        && candidate.getRotationSpeed() != null),
                "every entity entry carries the kinematics");

        // Only the entity kind moves: building/item entries answer null for all three fields,
        // and an old client falls back to pure position extrapolation on their absence.
        var buildings = service.registry("building", null).getBody();
        assertNotNull(buildings);
        assertTrue(buildings.stream().allMatch(candidate -> candidate.getMaxSpeed() == null
                        && candidate.getAccelerationSpeed() == null
                        && candidate.getDecelerationSpeed() == null
                        && candidate.getRotationSpeed() == null),
                "building entries carry no kinematics");
    }

    @Test
    @DisplayName("registry en-US 解析：displayName/description 来自语言包且回退为键本身")
    void registryResolvesDisplayTextsPerLanguage() {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerContentService(fx.engine);

        var english = service.registry("entity", "en-US").getBody();
        assertNotNull(english);
        var englishPlayer = english.stream()
                .filter(candidate -> candidate.getName().equals(OcServerTestContent.PLAYER_ENTITY_KEY))
                .findFirst().orElseThrow();
        assertEquals("Player", englishPlayer.getDisplayName(),
                "the built-in en-US pack rendering of the name key");
        assertEquals("The player's own body: the engine built-in unit every player starts as.",
                englishPlayer.getDescription(), "the built-in en-US pack rendering of the description key");

        // A language no pack answers for: every key falls back to itself.
        var unresolved = service.registry("item", "de-DE").getBody();
        assertNotNull(unresolved);
        var ore = unresolved.stream()
                .filter(candidate -> candidate.getName().equals(OcEngine.IRON_ORE_ITEM_KEY))
                .findFirst().orElseThrow();
        assertEquals(OcEngine.IRON_ORE_ITEM_KEY, ore.getDisplayName());
        assertEquals(OcEngine.IRON_ORE_ITEM_KEY + ".description", ore.getDescription());
    }

    @Test
    @DisplayName("registry building 条目携带 textureUrl；item 条目携带 iconUrl")
    void buildingAndItemEntriesCarryTheirLinks() throws Exception {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerContentService(fx.engine);
        // The fixture's warehouse type: the test content plugin registered its own under the
        // built-in key.
        warehouseType(fx).setTexture(URI.create("http://textures.test/warehouse.svg").toURL());

        var buildings = service.registry("building", null).getBody();
        assertNotNull(buildings);
        var buildingEntry = buildings.stream()
                .filter(candidate -> candidate.getName().equals(OcServerTestContent.WAREHOUSE_BUILDING_KEY))
                .findFirst().orElseThrow();
        assertEquals("/public/oc/texture?kind=building&name=" + OcServerTestContent.WAREHOUSE_BUILDING_KEY,
                buildingEntry.getTextureUrl());

        var items = service.registry("item", null).getBody();
        assertNotNull(items);
        var oreEntry = items.stream()
                .filter(candidate -> candidate.getName().equals(OcEngine.IRON_ORE_ITEM_KEY))
                .findFirst().orElseThrow();
        assertEquals("/public/oc/texture?kind=item&name=" + OcEngine.IRON_ORE_ITEM_KEY,
                oreEntry.getIconUrl(), "the icon link rides the item listing");
        assertNull(oreEntry.getTextureUrl(), "item entries carry no texture link");
    }

    @Test
    @DisplayName("registry 炮塔贴图：tank/turret-post 带首个炮塔的 kind=turret 链接，无炮塔类型为 null")
    void turretCarryingEntriesCarryTheFirstTurretsTextureLink() throws Exception {
        var fx = OcServerTestSupport.fixture();
        registerTankWithCannon(fx);
        registerTurretPostWithCannon(fx);
        var service = new OcServerContentService(fx.engine);

        var entities = service.registry("entity", null).getBody();
        assertNotNull(entities);
        var tankEntry = entryNamed(entities, TANK_ENTITY_KEY);
        assertEquals("/public/oc/texture?kind=turret&name=" + TANK_CANNON_TURRET_KEY,
                tankEntry.getTurretTextureUrl(),
                "the turret layer link points at the first turret's texture through kind=turret");
        assertEquals("/public/oc/texture?kind=entity&name=" + TANK_ENTITY_KEY,
                tankEntry.getTextureUrl(), "the hull link is unchanged");
        assertNull(entryNamed(entities, OcServerTestContent.PLAYER_ENTITY_KEY).getTurretTextureUrl(),
                "an entity without a turret carries no turret layer link");

        var buildings = service.registry("building", null).getBody();
        assertNotNull(buildings);
        var postEntry = entryNamed(buildings, TURRET_POST_BUILDING_KEY);
        assertEquals("/public/oc/texture?kind=turret&name=" + POST_CANNON_TURRET_KEY,
                postEntry.getTurretTextureUrl());
        assertEquals("/public/oc/texture?kind=building&name=" + TURRET_POST_BUILDING_KEY,
                postEntry.getTextureUrl(), "the base link is unchanged");
        assertNull(entryNamed(buildings, OcServerTestContent.WAREHOUSE_BUILDING_KEY)
                        .getTurretTextureUrl(),
                "a building without a turret carries no turret layer link");
    }

    @Test
    @DisplayName("texture 端点 kind=turret：炮塔贴图按 SVG 下发；旧 entity/building kind 行为不变")
    void turretTextureServesTheTurretTypesOwnTexture() throws Exception {
        var fx = OcServerTestSupport.fixture();
        registerTankWithCannon(fx);
        registerTurretPostWithCannon(fx);
        var service = new OcServerContentService(fx.engine);
        byte[] tankTurret = "<svg xmlns='http://www.w3.org/2000/svg'><rect width='32' height='32'/></svg>"
                .getBytes(StandardCharsets.UTF_8);
        byte[] postTurret = "<svg xmlns='http://www.w3.org/2000/svg'><rect width='16' height='16'/></svg>"
                .getBytes(StandardCharsets.UTF_8);
        byte[] tankHull = "<svg xmlns='http://www.w3.org/2000/svg'><rect width='8' height='8'/></svg>"
                .getBytes(StandardCharsets.UTF_8);
        service.setTextureReader(url -> {
            String path = url.getPath();
            if (path.endsWith("tank-turret.svg")) {
                return tankTurret;
            }
            if (path.endsWith("turret-post-turret.svg")) {
                return postTurret;
            }
            if (path.endsWith("tank-hull.svg")) {
                return tankHull;
            }
            throw new AssertionError("unexpected texture URL " + url);
        });

        var tankResponse = service.texture("turret", TANK_CANNON_TURRET_KEY);
        assertEquals(200, tankResponse.getStatusCode().value());
        assertEquals(MediaType.parseMediaType("image/svg+xml"),
                tankResponse.getHeaders().getContentType());
        assertArrayEquals(tankTurret, tankResponse.getBody(),
                "kind=turret streams the turret type's own texture bytes");

        var postResponse = service.texture("turret", POST_CANNON_TURRET_KEY);
        assertEquals(200, postResponse.getStatusCode().value());
        assertArrayEquals(postTurret, postResponse.getBody());

        // The old entity kind still answers the type's own (hull) texture: adding the turret
        // kind did not change what entity/building links serve.
        var hullResponse = service.texture("entity", TANK_ENTITY_KEY);
        assertEquals(200, hullResponse.getStatusCode().value());
        assertArrayEquals(tankHull, hullResponse.getBody());

        // Unknown turret names answer the shared 404, like every other texture kind.
        var unknown = service.texture("turret", "no-such-turret");
        assertEquals(404, unknown.getStatusCode().value());
        assertEquals("Texture not found", unknown.getHeaders().getFirst("description"));
    }

    @Test
    @DisplayName("registry recipe 条目聚合 craft/train/build 三张配方注册表")
    void recipeRegistryListsAllRecipeFamilies() {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerContentService(fx.engine);

        var body = service.registry("recipe", null).getBody();

        assertNotNull(body);
        for (String expected : new String[]{OcServerTestContent.SMELT_IRON_RECIPE_KEY,
                OcServerTestContent.PLAYER_RECIPE_KEY, OcServerTestContent.BUILD_WAREHOUSE_RECIPE_KEY}) {
            assertTrue(body.stream().anyMatch(candidate -> candidate.getName().equals(expected)),
                    "the " + expected + " recipe family rides the listing");
        }
    }

    @Test
    @DisplayName("registry 建造预览：building/build 配方带 footprint 与 tilesCanBeOn，build 配方另带 output；其它 kind 为 null")
    void buildingAndBuildRecipeEntriesCarryBuildPreviewData() {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerContentService(fx.engine);
        var warehouse = warehouseType(fx);
        var buildable = new OcEngineTileTag("oc.servertest.tile-tag.buildable",
                "oc.servertest.tile-tag.buildable.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
        var land = new OcEngineTileTag("oc.servertest.tile-tag.land",
                "oc.servertest.tile-tag.land.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
        warehouse.getTilesCanBeOn().add(buildable);
        warehouse.getTilesCanBeOn().add(land);
        // A second building with no terrain bound: the registry must answer an empty list (any
        // ground), never null, so the client can tell "no constraint" from "older server".
        var plain = new OcEngineBuilding("oc.servertest.building.plain",
                "oc.servertest.building.plain.description", 0L);
        fx.engine.registryOf(OcEngineApiBuilding.class).put(plain.getNameKey(), plain);

        var buildings = service.registry("building", null).getBody();
        assertNotNull(buildings);
        var warehouseEntry = entryNamed(buildings, OcServerTestContent.WAREHOUSE_BUILDING_KEY);
        assertNotNull(warehouseEntry.getFootprint(), "building entries carry the footprint");
        assertEquals(2, warehouseEntry.getFootprint().getWidth(), "warehouse width from the type");
        assertEquals(2, warehouseEntry.getFootprint().getHeight(), "warehouse height from the type");
        assertEquals(List.of(buildable.getNameKey(), land.getNameKey()),
                warehouseEntry.getTilesCanBeOn(),
                "the entry carries the type's tile tags in the type's declared order");
        assertNull(warehouseEntry.getOutput(), "building entries carry no recipe output");
        var plainEntry = entryNamed(buildings, plain.getNameKey());
        assertEquals(1, plainEntry.getFootprint().getWidth(), "default footprint is one tile");
        assertEquals(1, plainEntry.getFootprint().getHeight());
        assertNotNull(plainEntry.getTilesCanBeOn(), "an unconstrained building sends an array");
        assertTrue(plainEntry.getTilesCanBeOn().isEmpty(),
                "an unconstrained building sends an empty tilesCanBeOn");

        var recipes = service.registry("recipe", null).getBody();
        assertNotNull(recipes);
        var buildEntry = entryNamed(recipes, OcServerTestContent.BUILD_WAREHOUSE_RECIPE_KEY);
        assertEquals(OcServerTestContent.WAREHOUSE_BUILDING_KEY, buildEntry.getOutput(),
                "the build recipe names its output building");
        assertNotNull(buildEntry.getFootprint(), "the build recipe mirrors its output's footprint");
        assertEquals(2, buildEntry.getFootprint().getWidth());
        assertEquals(2, buildEntry.getFootprint().getHeight());
        assertEquals(List.of(buildable.getNameKey(), land.getNameKey()),
                buildEntry.getTilesCanBeOn(),
                "the build recipe mirrors its output's tile tags");
        for (String recipe : new String[]{OcServerTestContent.SMELT_IRON_RECIPE_KEY,
                OcServerTestContent.PLAYER_RECIPE_KEY}) {
            var other = entryNamed(recipes, recipe);
            assertNull(other.getOutput(), "produce/train recipes carry no output building");
            assertNull(other.getFootprint(), "produce/train recipes carry no footprint");
            assertNull(other.getTilesCanBeOn(), "produce/train recipes carry no tile tags");
        }

        // Every non-building/non-build-recipe kind leaves all three fields absent.
        for (String kind : new String[]{"entity", "item", "tile", "portal"}) {
            var entries = service.registry(kind, null).getBody();
            assertNotNull(entries);
            assertTrue(entries.stream().allMatch(candidate -> candidate.getFootprint() == null
                            && candidate.getTilesCanBeOn() == null && candidate.getOutput() == null),
                    kind + " entries carry none of the build preview fields");
        }

        // The JSON wire names the client reads: footprint.width/height, tilesCanBeOn, output.
        var json = new ObjectMapper().valueToTree(warehouseEntry);
        assertEquals(2, json.get("footprint").get("width").asInt());
        assertEquals(2, json.get("footprint").get("height").asInt());
        assertEquals(2, json.get("tilesCanBeOn").size());
        assertEquals(buildable.getNameKey(), json.get("tilesCanBeOn").get(0).asText());
        var buildJson = new ObjectMapper().valueToTree(buildEntry);
        assertEquals(OcServerTestContent.WAREHOUSE_BUILDING_KEY,
                buildJson.get("output").asText());
        assertEquals(2, buildJson.get("footprint").get("width").asInt());
    }

    @Test
    @DisplayName("i18n 端点：返回该语言合并后的键值 map（en-US 引擎包 + zh-CN 插件覆盖）")
    void i18nEndpointServesTheMergedBundle() {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerContentService(fx.engine);

        var english = service.i18n("en-US").getBody();
        assertNotNull(english);
        assertEquals("Player", english.get(OcEngine.PLAYER_ENTITY_KEY),
                "the engine built-in pack's player text");
        assertEquals("Iron Ore", english.get(OcEngine.IRON_ORE_ITEM_KEY));
        assertEquals("Iron Ingot", english.get(OcEngine.IRON_INGOT_ITEM_KEY));
        assertEquals("Warehouse", english.get(OcEngine.WAREHOUSE_BUILDING_KEY));

        // Absent lang answers the zh-CN default: the fixture plugin pack with its overrides.
        var defaultLang = service.i18n(null).getBody();
        assertNotNull(defaultLang);
        assertEquals(OcServerTestContent.TestContentZhBundle.PLAYER_DISPLAY_NAME,
                defaultLang.get(OcEngine.PLAYER_ENTITY_KEY),
                "the plugin pack's zh-CN override of the built-in key");
        assertEquals(OcServerTestContent.TestContentZhBundle.SMELT_RECIPE_DISPLAY_NAME,
                defaultLang.get(OcServerTestContent.PLAYER_RECIPE_KEY));
    }

    @Test
    @DisplayName("i18n 端点 404：查无该语言的语言包（description header 携带原因）")
    void i18nEndpointAnswers404ForUnknownLanguage() {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerContentService(fx.engine);

        var response = service.i18n("fr-FR");
        assertEquals(404, response.getStatusCode().value());
        assertEquals("Language pack not found", response.getHeaders().getFirst("description"));
    }

    @Test
    @DisplayName("texture 端点 200：svg 按内容类型下发，第二次命中缓存不再读 URL")
    void textureServesSvgBytesThroughTheCache() throws Exception {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerContentService(fx.engine);
        AtomicInteger opens = new AtomicInteger();
        byte[] payload = "<svg xmlns='http://www.w3.org/2000/svg'/>".getBytes(StandardCharsets.UTF_8);
        service.setTextureReader(url -> {
            opens.incrementAndGet();
            return payload;
        });
        warehouseType(fx).setTexture(URI.create("http://textures.test/warehouse.svg").toURL());

        var first = service.texture("building", OcServerTestContent.WAREHOUSE_BUILDING_KEY);
        assertEquals(200, first.getStatusCode().value());
        assertEquals(MediaType.parseMediaType("image/svg+xml"), first.getHeaders().getContentType());
        assertArrayEquals(payload, first.getBody());

        var second = service.texture("building", OcServerTestContent.WAREHOUSE_BUILDING_KEY);
        assertEquals(200, second.getStatusCode().value());
        assertArrayEquals(payload, second.getBody());
        assertEquals(1, opens.get(), "the second request answered from the cache, not the URL");
        assertEquals(1, service.getTextureCache().size(), "one (kind, name) cache entry");
    }

    @Test
    @DisplayName("texture 真实读取路径：file URL 的 svg 字节原样下发")
    void realReaderServesFileUrlBytes(@TempDir Path tempDir) throws Exception {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerContentService(fx.engine);
        Path svg = tempDir.resolve("player.svg");
        Files.writeString(svg, "<svg xmlns='http://www.w3.org/2000/svg'><rect width='4' height='4'/></svg>",
                StandardCharsets.UTF_8);
        var player = (OcEngineEntity) fx.engine.registryOf(OcEngineApiEntity.class)
                .get(OcServerTestContent.PLAYER_ENTITY_KEY);
        player.setTexture(svg.toUri().toURL());

        var response = service.texture("entity", OcServerTestContent.PLAYER_ENTITY_KEY);

        assertEquals(200, response.getStatusCode().value());
        assertEquals("image/svg+xml", String.valueOf(response.getHeaders().getContentType()));
        assertArrayEquals(Files.readAllBytes(svg), response.getBody());
    }

    @Test
    @DisplayName("texture 404：未知名称与无贴图类型都答 Texture not found")
    void textureNotFoundCases() {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerContentService(fx.engine);

        var unknownName = service.texture("item", "no-such-item");
        assertEquals(404, unknownName.getStatusCode().value());
        assertEquals("Texture not found", unknownName.getHeaders().getFirst("description"));

        // The fixture's player type carries no texture — a registered name without a link is
        // the same known absence.
        var untextured = service.texture("entity", OcServerTestContent.PLAYER_ENTITY_KEY);
        assertEquals(404, untextured.getStatusCode().value());
        assertEquals("Texture not found", untextured.getHeaders().getFirst("description"));
    }

    @Test
    @DisplayName("texture 内容 URL 不可读时答 404 而非 500")
    void unreadableTextureUrlAnswers404() throws Exception {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerContentService(fx.engine);
        service.setTextureReader(url -> {
            throw new RuntimeException(new java.io.IOException("content URL unreachable"));
        });
        warehouseType(fx).setTexture(URI.create("http://assets.omnicom.invalid/warehouse.png").toURL());

        var response = service.texture("building", OcServerTestContent.WAREHOUSE_BUILDING_KEY);

        assertEquals(404, response.getStatusCode().value());
        assertEquals("Texture not found", response.getHeaders().getFirst("description"));
    }

    @Test
    @DisplayName("texture/registry 未知 kind 拒绝 400（各自的 description）")
    void unknownKindRejected() {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerContentService(fx.engine);

        var texture = service.texture("nope", OcServerTestContent.PLAYER_ENTITY_KEY);
        assertEquals(400, texture.getStatusCode().value());
        assertEquals("Unknown texture kind", texture.getHeaders().getFirst("description"));

        var registry = service.registry("nope", null);
        assertEquals(400, registry.getStatusCode().value());
        assertEquals("Unknown registry kind", registry.getHeaders().getFirst("description"));
    }

    // The fixture's warehouse building type (the test content plugin registered it under the
    // built-in key).
    private OcEngineBuilding warehouseType(OcServerTestSupport.Fixture fx) {
        for (var candidate : fx.engine.registryOf(
                io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding.class).values()) {
            if (candidate instanceof OcEngineBuilding building
                    && building.getNameKey().equals(OcServerTestContent.WAREHOUSE_BUILDING_KEY)) {
                return building;
            }
        }
        throw new AssertionError("no warehouse type registered");
    }

    // A minimal production-shaped tank: a textured hull plus one textured tank-cannon turret.
    private OcEngineEntity registerTankWithCannon(OcServerTestSupport.Fixture fx) throws Exception {
        var shell = new OcEngineBullet("oc.testplugin.bullet.tank-shell",
                "oc.testplugin.bullet.tank-shell.description", 0L);
        var cannon = new OcEngineTurret(TANK_CANNON_TURRET_KEY,
                TANK_CANNON_TURRET_KEY + ".description", 0L, shell);
        cannon.setTexture(URI.create("http://textures.test/entities/tank-turret.svg").toURL());
        fx.engine.registryOf(OcEngineApiTurret.class).put(cannon.getNameKey(), cannon);
        var tank = new OcEngineEntity(TANK_ENTITY_KEY, TANK_ENTITY_KEY + ".description", 0L);
        tank.setTexture(URI.create("http://textures.test/entities/tank-hull.svg").toURL());
        tank.getTurrets().add(cannon);
        fx.engine.registryOf(OcEngineApiEntity.class).put(tank.getNameKey(), tank);
        return tank;
    }

    // A minimal production-shaped turret post: a textured base plus one textured post-cannon.
    private OcEngineBuilding registerTurretPostWithCannon(OcServerTestSupport.Fixture fx)
            throws Exception {
        var shell = new OcEngineBullet("oc.testplugin.bullet.soldier-shell",
                "oc.testplugin.bullet.soldier-shell.description", 0L);
        var cannon = new OcEngineTurret(POST_CANNON_TURRET_KEY,
                POST_CANNON_TURRET_KEY + ".description", 0L, shell);
        cannon.setTexture(URI.create("http://textures.test/buildings/turret-post-turret.svg").toURL());
        fx.engine.registryOf(OcEngineApiTurret.class).put(cannon.getNameKey(), cannon);
        var post = new OcEngineBuilding(TURRET_POST_BUILDING_KEY,
                TURRET_POST_BUILDING_KEY + ".description", 0L);
        post.setTexture(URI.create("http://textures.test/buildings/turret-post-base.svg").toURL());
        post.getTurrets().add(cannon);
        fx.engine.registryOf(OcEngineApiBuilding.class).put(post.getNameKey(), post);
        return post;
    }

    private static OcRegistryEntry entryNamed(List<OcRegistryEntry> entries, String name) {
        return entries.stream()
                .filter(candidate -> candidate.getName().equals(name))
                .findFirst().orElseThrow();
    }

}
