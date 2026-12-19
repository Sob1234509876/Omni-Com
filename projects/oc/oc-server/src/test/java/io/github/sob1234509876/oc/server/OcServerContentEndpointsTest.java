package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.server.service.OcServerContentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.MediaType;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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

}
