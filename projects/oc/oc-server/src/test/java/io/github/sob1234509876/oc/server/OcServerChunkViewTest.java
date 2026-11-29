package io.github.sob1234509876.oc.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiSingleColorRenderInstruction;
import io.github.sob1234509876.oc.server.service.OcServerChunkView;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The chunk view render pipeline: every tile of the 64x64 grid ships exactly one single color
 * instruction next to the legacy palette+indices (which stay for the FTP codec), and the serialized
 * JSON matches the pinned contract one to one.
 */
class OcServerChunkViewTest {

    @Test
    @DisplayName("chunk 视图：4096 条 renders，type 均为 single-color，palette 序 0 的 tile 颜色与 renders[0] 一致")
    void chunkViewShipsOneRenderPerTile() {
        var fixture = OcServerTestSupport.fixture();
        OcEngineDimension dimension = fixture.engine.dimensions().get(0);
        // Test thread = engine thread: pre-load so the view answers from the live chunk (no FTP).
        dimension.loadChunk(0L, 0L);

        OcServerChunkView view = fixture.engineService.chunkView(0L, 0L, 0L);

        assertEquals(OcEngineApiChunk.DEFAULT_WIDTH * OcEngineApiChunk.DEFAULT_HEIGHT,
                view.getRenders().size());
        assertEquals(view.getIndices().size(), view.getRenders().size(),
                "one render instruction per codec index");

        for (var render : view.getRenders()) {
            assertEquals(OcEngineApiSingleColorRenderInstruction.TYPE, render.getType());
        }

        // Palette position 0 names the tile the first index points at; the first render must carry
        // exactly that tile's color.
        var firstTile = fixture.contentService.getTileTable().get(view.getIndices().get(0));
        assertEquals(firstTile.getColor(), view.getRenders().get(0).getColor());

        // World corners: row major, chunk * 64 + tile, widened to double. Index 64 is the first
        // tile of row 1, so its x wraps back to 0 while y steps to 1.
        assertEquals(0.0d, view.getRenders().get(0).getX());
        assertEquals(0.0d, view.getRenders().get(0).getY());
        assertEquals(1.0d, view.getRenders().get(1).getX());
        assertEquals(0.0d, view.getRenders().get(OcEngineApiChunk.DEFAULT_WIDTH).getX());
        assertEquals(1.0d, view.getRenders().get(OcEngineApiChunk.DEFAULT_WIDTH).getY());
    }

    @Test
    @DisplayName("chunk 视图 JSON：renders 数组按钉死契约序列化（type/x/y/color）")
    void chunkViewSerializesThePinnedContract() {
        var fixture = OcServerTestSupport.fixture();
        fixture.engine.dimensions().get(0).loadChunk(0L, 0L);
        OcServerChunkView view = fixture.engineService.chunkView(0L, 0L, 0L);

        var json = new ObjectMapper().valueToTree(view);

        var renders = json.get("renders");
        assertNotNull(renders, "the renders field must serialize");
        assertTrue(renders.isArray());
        assertEquals(OcEngineApiChunk.DEFAULT_WIDTH * OcEngineApiChunk.DEFAULT_HEIGHT, renders.size());

        var first = renders.get(0);
        assertEquals("single-color", first.get("type").asText());
        assertEquals(0.0d, first.get("x").asDouble());
        assertEquals(0.0d, first.get("y").asDouble());
        assertTrue(first.get("color").asText().matches("#[0-9a-fA-F]{6}"),
                "color must be a \"#RRGGBB\" hex string: " + first.get("color").asText());
        assertEquals(view.getRenders().get(0).getColor(), first.get("color").asText());
    }

}
