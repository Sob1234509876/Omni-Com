package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.gt.OcEnginePortal;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The portal site rule: a portal's 2x2 footprint must be entirely buildable ground (no water,
// no rock -- on hell the same tiles render as lava), so a portal can never spawn on lava. The
// terrain is stamped deterministically (one water tile inside a grass chunk) so every case is
// noise independent, mirroring the movement tests.
class OcEnginePortalSiteTest {

    private static final OcEnginePortal GATE = portal();

    private static OcEnginePortal portal() {
        var gate = new OcEnginePortal("gate", "the test gate", 0L);
        return gate;
    }

    // Grass chunk with a single water tile stamped at (2, 3), so a 2x2 footprint straddling
    // that tile is partially water.
    private static OcEngineDimension grassDimensionWithWater(OcEngine engine, long waterX, long waterY) {
        var dimension = OcEngineTestSupport.dimension(engine);
        var grass = new OcEngineTile("grass", "test grass", 0L, "#5a9e4b");
        var water = new OcEngineTile("water", "test water", 0L, "#3b6ea5");
        var chunk = dimension.loadChunk(0L, 0L);
        for (var ty = 0; ty < OcEngineChunk.DEFAULT_HEIGHT; ty++) {
            for (var tx = 0; tx < OcEngineChunk.DEFAULT_WIDTH; tx++) {
                chunk.setTile(tx, ty, grass);
            }
        }
        chunk.setTile((int) waterX, (int) waterY, water);
        return dimension;
    }

    @Test
    @DisplayName("全草地的 2x2 选址通过")
    void grassSitePasses() {
        OcEngine engine = OcEngineTestSupport.engine(1L);
        OcEngineDimension dimension = grassDimensionWithWater(engine, 2L, 3L);

        OcEngineInstances.requirePortalSite(engine, dimension, 10L, 10L);
    }

    @Test
    @DisplayName("footprint 触水即拒绝，并指出具体瓦片")
    void waterOverlappingSiteThrows() {
        OcEngine engine = OcEngineTestSupport.engine(1L);
        OcEngineDimension dimension = grassDimensionWithWater(engine, 2L, 3L);

        // 站在 (1,2) 的 2x2 覆盖 (1..2, 2..3)，包含水瓦 (2,3)
        var thrown = assertThrows(IllegalStateException.class,
                () -> OcEngineInstances.requirePortalSite(engine, dimension, 1L, 2L));
        assertTrue(thrown.getMessage().contains("(2,3)"), thrown.getMessage());
    }

    @Test
    @DisplayName("footprint 只有一格触水也拒绝")
    void partiallyWaterSiteThrows() {
        OcEngine engine = OcEngineTestSupport.engine(1L);
        OcEngineDimension dimension = grassDimensionWithWater(engine, 2L, 3L);

        // (2,2) 起步的 2x2 覆盖 (2..3, 2..3)，触到水瓦 (2,3)
        assertThrows(IllegalStateException.class,
                () -> OcEngineInstances.requirePortalSite(engine, dimension, 2L, 2L));
    }

    @Test
    @DisplayName("spawnPortal：合法选址生成并锚定落点，非法选址拒绝且不生成")
    void spawnPortalHonoursTheSiteRule() {
        OcEngine engine = OcEngineTestSupport.engine(1L);
        OcEngineDimension dimension = grassDimensionWithWater(engine, 2L, 3L);

        var placed = OcEngineInstances.spawnPortal(engine, dimension, GATE, 10L, 10L);
        assertNotNull(placed.getLocation(), "the placed portal anchors at its footprint origin");
        assertEquals(10L, placed.getLocation().getX());
        assertEquals(10L, placed.getLocation().getY());

        assertThrows(IllegalStateException.class,
                () -> OcEngineInstances.spawnPortal(engine, dimension, GATE, 2L, 2L));
    }

}
