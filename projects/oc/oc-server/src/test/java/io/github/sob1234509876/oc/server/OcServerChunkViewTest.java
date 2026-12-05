package io.github.sob1234509876.oc.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiSingleColorRenderInstruction;
import io.github.sob1234509876.oc.engine.sim.OcEngineNoiseChunkGenerator;
import io.github.sob1234509876.oc.server.service.OcServerChunkView;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The chunk view render pipeline: the view ships one single color instruction per tile table entry
// — one to one with the palette, no coordinates (the type level contract) — and the serialized
// JSON matches the pinned v2 contract one to one. The palette carries the generator constants'
// colors, so an FTP-restored chunk renders exactly like the noise preview that wrote it.
class OcServerChunkViewTest {

    // The pinned palette order and the colors the generator constants pin for each entry.
    private static final List<String> PALETTE_COLORS = List.of(
            OcEngineNoiseChunkGenerator.WATER_COLOR,
            OcEngineNoiseChunkGenerator.SAND_COLOR,
            OcEngineNoiseChunkGenerator.GRASS_COLOR,
            OcEngineNoiseChunkGenerator.FOREST_COLOR,
            OcEngineNoiseChunkGenerator.HILL_COLOR,
            OcEngineNoiseChunkGenerator.ROCK_COLOR);

    @Test
    @DisplayName("chunk 视图：renders 每 tile 类型一条，与 palette 一一对应且颜色等于生成器常量")
    void chunkViewShipsOneRenderPerTileType() {
        var fixture = OcServerTestSupport.fixture();
        OcEngineDimension dimension = fixture.engine.dimensions().get(0);
        // Test thread = engine thread: pre-load so the view answers from the live chunk (no FTP).
        dimension.loadChunk(0L, 0L);

        OcServerChunkView view = fixture.engineService.chunkView(0L, 0L, 0L);

        assertEquals(PALETTE_COLORS.size(), view.getRenders().size(),
                "one render instruction per tile table entry");
        assertEquals(view.getPalette().size(), view.getRenders().size(),
                "renders align one to one with the palette");

        for (int i = 0; i < view.getRenders().size(); i++) {
            assertEquals(OcEngineApiSingleColorRenderInstruction.TYPE,
                    view.getRenders().get(i).getType());
            assertEquals(PALETTE_COLORS.get(i), view.getRenders().get(i).getColor(),
                    "renders[" + i + "] must carry the color of palette[" + i + "] ("
                            + view.getPalette().get(i) + ")");
        }
    }

    @Test
    @DisplayName("chunk 视图 JSON：renders 按钉死 v2 契约序列化（仅 type/color，无 x/y 键）")
    void chunkViewSerializesThePinnedContract() {
        var fixture = OcServerTestSupport.fixture();
        fixture.engine.dimensions().get(0).loadChunk(0L, 0L);
        OcServerChunkView view = fixture.engineService.chunkView(0L, 0L, 0L);

        var json = new ObjectMapper().valueToTree(view);

        var renders = json.get("renders");
        assertNotNull(renders, "the renders field must serialize");
        assertTrue(renders.isArray());
        assertEquals(view.getPalette().size(), renders.size());

        var first = renders.get(0);
        assertEquals("single-color", first.get("type").asText());
        assertTrue(first.get("color").asText().matches("#[0-9a-fA-F]{6}"),
                "color must be a \"#RRGGBB\" hex string: " + first.get("color").asText());
        assertEquals(view.getRenders().get(0).getColor(), first.get("color").asText());
        assertNull(first.get("x"), "the type level instruction must not serialize an x key");
        assertNull(first.get("y"), "the type level instruction must not serialize a y key");
    }

}
