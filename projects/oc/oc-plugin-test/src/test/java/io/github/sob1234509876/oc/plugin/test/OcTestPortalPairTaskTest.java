package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The opening portal pair: once the first base warehouse stands, the task stands a bidirectional
// gate pair — one gate beside the base, one on a walkable non-lava hell patch — with each
// destination set to the other gate's footprint anchor (the landing tiles the site rule
// guarantees standable). One behaviour group per @Test.
class OcTestPortalPairTaskTest {

    // Places a fresh 2x2 warehouse at the pinned open origin ground of the surface dimension.
    private static OcEngineBuildingInstance placeWarehouse(OcEngine engine) {
        OcEngineDimension surface = engine.dimensions().get(0);
        var warehouseType = (OcEngineBuilding) engine.registryOf(OcEngineApiBuilding.class)
                .get(OcTestContentFactory.WAREHOUSE_BUILDING_KEY);
        var warehouse = OcEngineInstances.instantiate(engine, warehouseType);
        warehouse.setLocation(new OcEngineLocation(surface, 0L, 0L));
        surface.loadChunk(0L, 0L).placeBuilding(warehouse);
        return warehouse;
    }

    @Test
    @DisplayName("传送门对：仓库落位后两侧各一张 gate，目的地互相指向对方锚点，落点全可站立")
    void pairPlacesBidirectionalWithStandableLandings() {
        OcEngine engine = OcTestSupport.engine(31L);
        OcEngineDimension surface = engine.dimensions().get(0);
        OcEngineDimension hell = engine.dimensions().get(1);
        placeWarehouse(engine);

        assertTrue(OcTestPortalPairTask.placePair(engine), "the pair placed in one sweep");

        assertEquals(1, surface.getPortals().size(), "the surface gate");
        assertEquals(1, hell.getPortals().size(), "the hell gate");
        OcEnginePortalInstance surfaceGate = surface.getPortals().get(0);
        OcEnginePortalInstance hellGate = hell.getPortals().get(0);

        // Crossed destinations: each gate points at the other's footprint anchor.
        assertNotNull(surfaceGate.getDestination());
        assertEquals(OcTestContentFactory.HELL_DIMENSION_NAME,
                surfaceGate.getDestination().getDimension().getNameKey());
        assertEquals(hellGate.getLocation().getX(), surfaceGate.getDestination().getX());
        assertEquals(hellGate.getLocation().getY(), surfaceGate.getDestination().getY());
        assertNotNull(hellGate.getDestination());
        assertEquals(surface.getNameKey(), hellGate.getDestination().getDimension().getNameKey());
        assertEquals(surfaceGate.getLocation().getX(), hellGate.getDestination().getX());
        assertEquals(surfaceGate.getLocation().getY(), hellGate.getDestination().getY());

        // The gate type is the plugin's crew filtered gate; both sites stand on validated
        // ground (the spawn entry re-checks, so a lava/water footprint would have thrown).
        assertEquals(OcTestContentFactory.GATE_PORTAL_KEY, surfaceGate.getType().getNameKey());
        assertEquals(OcTestContentFactory.GATE_PORTAL_KEY, hellGate.getType().getNameKey());
        OcEngineInstances.requirePortalSite(engine, surface,
                surfaceGate.getLocation().getX(), surfaceGate.getLocation().getY());
        OcEngineInstances.requirePortalSite(engine, hell,
                hellGate.getLocation().getX(), hellGate.getLocation().getY());
        // And the surface gate actually stands clear of the warehouse 2x2 at the origin.
        assertFalse(surfaceGate.getLocation().getX() < 2 && surfaceGate.getLocation().getY() < 2,
                "the surface gate leaves the warehouse rectangle");
    }

    @Test
    @DisplayName("重启不叠门：任一维度已有门（持久化恢复的开局对）时不再生成第二对")
    void anExistingGateStopsThePairFromMintingAgain() {
        OcEngine engine = OcTestSupport.engine(32L);
        placeWarehouse(engine);
        assertTrue(OcTestPortalPairTask.placePair(engine), "the pair placed in one sweep");
        int surfaceGates = engine.dimensions().get(0).getPortals().size();
        int hellGates = engine.dimensions().get(1).getPortals().size();

        // The `placed` flag is process memory: a restart runs the sweep again against the
        // pair the portal restore stood back up. It must report done and mint nothing.
        assertTrue(OcTestPortalPairTask.placePair(engine), "a standing pair counts as placed");
        assertEquals(surfaceGates, engine.dimensions().get(0).getPortals().size(),
                "no second surface gate");
        assertEquals(hellGates, engine.dimensions().get(1).getPortals().size(),
                "no second hell gate");
    }

    @Test
    @DisplayName("确定性：同 seed 同仓库重放得到同两块门址")
    void replayPlacesTheSameSites() {
        OcEngine first = OcTestSupport.engine(32L);
        placeWarehouse(first);
        assertTrue(OcTestPortalPairTask.placePair(first));
        OcEnginePortalInstance firstGate = first.dimensions().get(0).getPortals().get(0);
        OcEnginePortalInstance firstHellGate = first.dimensions().get(1).getPortals().get(0);

        OcEngine second = OcTestSupport.engine(32L);
        placeWarehouse(second);
        assertTrue(OcTestPortalPairTask.placePair(second));
        OcEnginePortalInstance secondGate = second.dimensions().get(0).getPortals().get(0);
        OcEnginePortalInstance secondHellGate = second.dimensions().get(1).getPortals().get(0);

        assertEquals(firstGate.getLocation().getX(), secondGate.getLocation().getX());
        assertEquals(firstGate.getLocation().getY(), secondGate.getLocation().getY());
        assertEquals(firstHellGate.getLocation().getX(), secondHellGate.getLocation().getX());
        assertEquals(firstHellGate.getLocation().getY(), secondHellGate.getLocation().getY());
    }

    @Test
    @DisplayName("自续任务：无仓库时静默等待，仓库落位后一个扫描周期内成对并只放一对")
    void taskWaitsForTheWarehouseThenPlacesOnce() {
        // The plugin's onRegister already submitted the self-continuing pair task.
        OcEngine engine = OcTestSupport.engine(33L);

        // Without a warehouse the sweeps do nothing: 25 ticks stay portal free.
        for (int i = 0; i < 25; i++) {
            engine.tick();
        }
        assertEquals(0, engine.dimensions().get(0).getPortals().size());

        placeWarehouse(engine);
        // The next sweep (every 20 ticks) stands the pair and stops resubmitting.
        for (int i = 0; i < 25; i++) {
            engine.tick();
        }
        assertEquals(1, engine.dimensions().get(0).getPortals().size());
        assertEquals(1, engine.dimensions().get(1).getPortals().size());

        // One pair is the whole demand: a second base warehouse changes nothing.
        placeWarehouse(engine);
        for (int i = 0; i < 25; i++) {
            engine.tick();
        }
        assertEquals(1, engine.dimensions().get(0).getPortals().size());
    }
}
