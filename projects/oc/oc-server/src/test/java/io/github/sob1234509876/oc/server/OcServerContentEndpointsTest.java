package io.github.sob1234509876.oc.server;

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
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The public content surface: the per-kind registry listing (with the textureUrl/iconUrl links
// the client's sprite layer consumes) and the texture byte stream behind those links, including
// the (kind, name) cache behaviour. One endpoint behaviour group per @Test.
class OcServerContentEndpointsTest {

    @Test
    @DisplayName("registry entity 条目携带 textureUrl 相对路径；无贴图类型该字段缺席")
    void entityRegistryEntriesCarryTextureUrl() throws Exception {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerContentService(fx.engine);
        var player = (OcEngineEntity) fx.engine.registryOf(OcEngineApiEntity.class).get("player");
        player.setTexture(URI.create("http://textures.test/player.svg").toURL());

        var body = service.registry("entity").getBody();

        assertNotNull(body);
        assertFalse(body.isEmpty(), "the entity registry lists the registered types");
        var entry = body.stream().filter(candidate -> candidate.getName().equals("player"))
                .findFirst().orElseThrow();
        assertEquals("/public/oc/texture?kind=entity&name=player", entry.getTextureUrl(),
                "the link is the relative texture path the client resolves against its base url");
        assertNull(entry.getIconUrl(), "entity entries carry no icon link");
        assertTrue(body.stream().filter(candidate -> !candidate.getName().equals("player"))
                        .allMatch(candidate -> candidate.getTextureUrl() == null
                                && candidate.getIconUrl() == null),
                "a type without a texture answers no link instead of a dead one");
    }

    @Test
    @DisplayName("registry building 条目携带 textureUrl；item 条目携带 iconUrl")
    void buildingAndItemEntriesCarryTheirLinks() throws Exception {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerContentService(fx.engine);
        // The fixture's warehouse type: the test content plugin registered its own under the
        // built-in name.
        warehouseType(fx).setTexture(URI.create("http://textures.test/warehouse.svg").toURL());

        var buildings = service.registry("building").getBody();
        assertNotNull(buildings);
        var buildingEntry = buildings.stream()
                .filter(candidate -> candidate.getName().equals("warehouse")).findFirst().orElseThrow();
        assertEquals("/public/oc/texture?kind=building&name=warehouse", buildingEntry.getTextureUrl());

        var items = service.registry("item").getBody();
        assertNotNull(items);
        var oreEntry = items.stream()
                .filter(candidate -> candidate.getName().equals("iron-ore")).findFirst().orElseThrow();
        assertEquals("/public/oc/texture?kind=item&name=iron-ore", oreEntry.getIconUrl(),
                "the icon link rides the item listing");
        assertNull(oreEntry.getTextureUrl(), "item entries carry no texture link");
    }

    @Test
    @DisplayName("registry recipe 条目聚合 craft/train/build 三张配方注册表")
    void recipeRegistryListsAllRecipeFamilies() {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerContentService(fx.engine);

        var body = service.registry("recipe").getBody();

        assertNotNull(body);
        for (String expected : new String[]{"smelt-iron", "train-player", "build-warehouse"}) {
            assertTrue(body.stream().anyMatch(candidate -> candidate.getName().equals(expected)),
                    "the " + expected + " recipe family rides the listing");
        }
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

        var first = service.texture("building", "warehouse");
        assertEquals(200, first.getStatusCode().value());
        assertEquals(MediaType.parseMediaType("image/svg+xml"), first.getHeaders().getContentType());
        assertArrayEquals(payload, first.getBody());

        var second = service.texture("building", "warehouse");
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
        var player = (OcEngineEntity) fx.engine.registryOf(OcEngineApiEntity.class).get("player");
        player.setTexture(svg.toUri().toURL());

        var response = service.texture("entity", "player");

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
        var untextured = service.texture("entity", "player");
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

        var response = service.texture("building", "warehouse");

        assertEquals(404, response.getStatusCode().value());
        assertEquals("Texture not found", response.getHeaders().getFirst("description"));
    }

    @Test
    @DisplayName("texture/registry 未知 kind 拒绝 400（各自的 description）")
    void unknownKindRejected() {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerContentService(fx.engine);

        var texture = service.texture("nope", "player");
        assertEquals(400, texture.getStatusCode().value());
        assertEquals("Unknown texture kind", texture.getHeaders().getFirst("description"));

        var registry = service.registry("nope");
        assertEquals(400, registry.getStatusCode().value());
        assertEquals("Unknown registry kind", registry.getHeaders().getFirst("description"));
    }

    // The fixture's warehouse building type (the test content plugin registered it under the
    // built-in name).
    private OcEngineBuilding warehouseType(OcServerTestSupport.Fixture fx) {
        for (var candidate : fx.engine.registryOf(
                io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding.class).values()) {
            if (candidate instanceof OcEngineBuilding building
                    && building.getName().equals("warehouse")) {
                return building;
            }
        }
        throw new AssertionError("no warehouse type registered");
    }

}
