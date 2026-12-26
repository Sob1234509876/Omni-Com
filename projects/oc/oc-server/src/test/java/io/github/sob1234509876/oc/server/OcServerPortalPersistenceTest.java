package io.github.sob1234509876.oc.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineInventoryAccess;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineLocation;
import io.github.sob1234509876.oc.engine.OcEnginePlugins;
import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilderInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortal;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortal;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineOrderProgressSystem;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommandType;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiBuilding;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiPortalDoc;
import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import io.github.sob1234509876.oc.server.dao.ftp.OcServerFtpChunkDao;
import io.github.sob1234509876.oc.server.service.OcServerDirtyTrackerService;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import io.github.sob1234509876.oc.server.service.OcServerEventBusService;
import io.github.sob1234509876.oc.server.service.OcServerOrderFrameService;
import io.github.sob1234509876.oc.server.service.OcServerTickCollectorService;
import io.github.sob1234509876.oc.server.service.OcServerTilePaletteService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The placed portal documents (the ocServerApiPortal collection): a gate the player built saves
// with everything needed to stand it back up, a restart restores it exactly once, a lifted gate
// takes its document with it, and a gate site that completed into nothing is repaired at boot.
// A "restart" is a fresh engine over the same in-memory stores, exactly what the server does.
class OcServerPortalPersistenceTest {

    private static final long GATE_X = 8L;
    private static final long GATE_Y = 8L;
    private static final String GATE = "oc.servertest.persisted-gate";
    private static final String GATE_SITE = "oc.servertest.building.gate-site";
    private static final String GATE_RECIPE = "oc.servertest.build-recipe.build-gate";

    // The stores that survive a restart.
    private record Stores(OcServerTestDaos.MapWorldDao world, OcServerTestDaos.MapEntityDao entities,
            OcServerTestDaos.MapBuildingDao buildings, OcServerTestDaos.MapPortalDocDao portals,
            OcServerTestDaos.MapInstructionDao instructions) {

        static Stores fresh() {
            return new Stores(new OcServerTestDaos.MapWorldDao(), new OcServerTestDaos.MapEntityDao(),
                    new OcServerTestDaos.MapBuildingDao(), new OcServerTestDaos.MapPortalDocDao(),
                    new OcServerTestDaos.MapInstructionDao());
        }
    }

    // One process: a fresh engine and service over the given stores.
    private record Run(OcEngine engine, OcServerTickCollectorService tickCollector,
            OcServerDirtyTrackerService dirtyTracker, OcServerOrderFrameService orderFrames,
            OcServerEngineService service) {

        void scan() {
            dirtyTracker.afterTick(engine);
        }
    }

    @Test
    @DisplayName("保存 → 重启 → 恢复：类型/维度/锚点/目的地/流量完整重建，且只恢复一次")
    void aPlacedGateSurvivesTheRestartExactlyOnce() {
        var stores = Stores.fresh();
        var first = boot(stores);
        var gate = OcEngineInstances.spawnPortal(first.engine(), first.engine().dimensions().get(0),
                gateType(), GATE_X, GATE_Y);
        gate.setFlow(OcEngineAmounts.natural(7L));
        gate.setDestination(new OcEngineLocation(first.engine().dimensions().get(0), 3L, 4L));

        first.scan();
        first.service().saveOnce();
        assertEquals(1, stores.portals().portalDocs.size(), "the gate has a document");
        long oldDocId = stores.portals().portalDocs.keySet().iterator().next();
        assertEquals("7", stores.portals().portalDocs.get(oldDocId).getFlow(),
                "the document carries the exact budget");

        var second = boot(stores);
        var gates = second.engine().dimensions().get(0).getPortals();
        assertEquals(1, gates.size(), "the gate is back, once");
        var restored = gates.get(0);
        assertEquals(GATE, restored.getType().getNameKey());
        assertEquals(GATE_X, restored.getLocation().getX());
        assertEquals(GATE_Y, restored.getLocation().getY());
        assertTrue(second.engine().dimensions().get(0) == restored.getLocation().getDimension(),
                "the gate stands in the same dimension");
        assertEquals(0L, restored.getFlow().compareTo(OcEngineAmounts.natural(7L)));
        assertNotNull(restored.getDestination());
        assertEquals(3L, restored.getDestination().getX());
        assertEquals(4L, restored.getDestination().getY());
        // The id counter restarts with the process, so the re-minted id may equal the old one or
        // not — the chain must hold either way.
        long newDocId = OcServerEngineService.apiId(restored.getId());

        // Idempotent: the same document restores nothing twice.
        assertNull(second.service().restorePortal(stores.portals().portalDocs.get(oldDocId)));
        assertEquals(1, second.engine().dimensions().get(0).getPortals().size());

        // The replacement document lands, then the consumed one goes one pass later.
        second.scan();
        second.service().saveOnce();
        assertTrue(stores.portals().portalDocs.containsKey(newDocId), "the replacement is saved");
        second.service().saveOnce();
        assertEquals(1, stores.portals().portalDocs.size(), "the consumed document is gone");
        assertTrue(stores.portals().portalDocs.containsKey(newDocId));
    }

    @Test
    @DisplayName("拆除：门离开世界后文档被删除")
    void aLiftedGateTakesItsDocument() {
        var stores = Stores.fresh();
        var run = boot(stores);
        var gate = OcEngineInstances.spawnPortal(run.engine(), run.engine().dimensions().get(0),
                gateType(), GATE_X, GATE_Y);
        run.scan();
        run.service().saveOnce();
        assertEquals(1, stores.portals().portalDocs.size());

        assertTrue(OcEngineInstances.removePortal(run.engine(), gate));
        run.scan();
        run.service().saveOnce();

        assertTrue(stores.portals().portalDocs.isEmpty(), "the lifted gate's document is deleted");
        assertTrue(run.engine().dimensions().get(0).getPortals().isEmpty());
    }

    @Test
    @DisplayName("未配对的门恢复后回到配对队列：下一扇建成的门与它配对")
    void aRestoredUnpairedGatePairsWithTheNextBuiltOne() {
        var stores = Stores.fresh();
        var first = boot(stores);
        OcEngineInstances.spawnPortal(first.engine(), first.engine().dimensions().get(0),
                gateType(), GATE_X, GATE_Y);
        first.scan();
        first.service().saveOnce();
        assertNull(stores.portals().portalDocs.values().iterator().next().getDestinationDimensionId(),
                "the gate stood unpaired when the server stopped");

        var second = boot(stores);
        var recipe = (OcEngineBuildRecipe) second.engine().registryOf(OcEngineApiBuildRecipe.class)
                .get(GATE_RECIPE);

        // A fast builder whose bag pays the recipe, and a site the gate's ground rule accepts.
        var builder = builder(second);
        var site = freeGateSite(second, recipe);
        var command = second.service().submitCommand(buildCommand(second, builder, recipe, site));
        assertNotNull(command);

        int ticks = 0;
        while (second.engine().dimensions().get(0).getPortals().size() < 2 && ticks++ < 3000)
            second.engine().tick();
        var gates = second.engine().dimensions().get(0).getPortals();
        assertEquals(2, gates.size(), "the built gate stands next to the restored one");

        var restored = gateAt(second, GATE_X, GATE_Y);
        var built = gates.get(0) == restored ? gates.get(1) : gates.get(0);
        assertNotNull(restored.getDestination(), "the restored gate paired with the built one");
        assertEquals(built.getLocation().getX(), restored.getDestination().getX());
        assertEquals(built.getLocation().getY(), restored.getDestination().getY());
        assertNotNull(built.getDestination());
        assertEquals(GATE_X, built.getDestination().getX());
        assertEquals(GATE_Y, built.getDestination().getY());
    }

    @Test
    @DisplayName("门工地残留：完工的 gate-site 建筑没有门时，启动重铸门并删除建筑文档")
    void anOrphanedGateSiteIsRepairedAtBoot() {
        var stores = Stores.fresh();
        boot(stores);
        long siteId = 9001L;
        var site = new OcServerApiBuilding();
        site.setId(siteId);
        site.setTypeName(GATE_SITE);
        site.setDimensionId(0L);
        site.setX(GATE_X);
        site.setY(GATE_Y);
        stores.buildings().buildings.put(siteId, site);
        long elsewhereId = 9002L;
        var elsewhere = new OcServerApiBuilding();
        elsewhere.setId(elsewhereId);
        elsewhere.setTypeName(OcServerTestContent.WAREHOUSE_BUILDING_KEY);
        elsewhere.setDimensionId(0L);
        elsewhere.setX(30L);
        elsewhere.setY(30L);
        stores.buildings().buildings.put(elsewhereId, elsewhere);

        var run = boot(stores);

        var gate = gateAt(run, GATE_X, GATE_Y);
        assertNotNull(gate, "the gate was re-minted on the site's anchor");
        assertEquals(GATE, gate.getType().getNameKey());
        assertNull(gate.getDestination(), "the re-minted gate waits for a peer");
        assertFalse(stores.buildings().buildings.containsKey(siteId),
                "the leftover gate site's document is gone");
        assertTrue(stores.buildings().buildings.containsKey(elsewhereId),
                "an ordinary building is not touched");
        run.scan();
        run.service().saveOnce();
        assertEquals(1, stores.portals().portalDocs.size(), "the re-minted gate is persisted");
    }

    // ---------- helpers ----------

    // A fresh engine with the content plugin and the test gate type, wired to the stores.
    private static Run boot(Stores stores) {
        var engine = new OcEngine(42L);
        engine.init();
        var plugin = OcEnginePlugins.load(OcServerTestSupport.testClassesDirectory(), List.of(),
                OcServerTestContent.PLUGIN_CLASS);
        plugin.onRegister(engine);
        engine.registryOf(OcEngineApiPortal.class).put(GATE, gateType());
        // The player-buildable gate: a gate-site recipe whose completion spawns the test gate.
        var site = new OcEngineBuilding(GATE_SITE, "the test gate site", 0L);
        site.setWidth(OcEngineInstances.PORTAL_FOOTPRINT);
        site.setHeight(OcEngineInstances.PORTAL_FOOTPRINT);
        var recipe = new OcEngineBuildRecipe(GATE_RECIPE, "the test gate recipe", 0L, site);
        recipe.getInput().add(OcEngineItemStack.of(
                (OcEngineItem) engine.registryOf(OcEngineApiItem.class).get(OcEngine.IRON_ORE_ITEM_KEY),
                OcEngineAmounts.ONE));
        recipe.setPortalSite(true);
        recipe.setPortalType(gateType());
        engine.registryOf(OcEngineApiBuildRecipe.class).put(GATE_RECIPE, recipe);

        var tickCollector = new OcServerTickCollectorService();
        var dirtyTracker = new OcServerDirtyTrackerService(tickCollector);
        var properties = new OcServerPropertyComponent();
        properties.setTickRateMillis(1_000_000_000L);
        properties.setSaveIntervalMillis(1_000_000_000L);
        var orderFrames = new OcServerOrderFrameService(properties);
        var eventBus = new OcServerEventBusService(new ObjectMapper(), dimensionId ->
                new OcServerEventBusService.OcServerDimensionSnapshot(engine.getTick(), List.of()));
        var service = new OcServerEngineService(engine, stores.world(), stores.entities(),
                stores.buildings(), stores.portals(), stores.instructions(), new OcServerFtpChunkDao(),
                new OcServerTilePaletteService(), dirtyTracker, tickCollector, orderFrames, eventBus,
                properties);
        service.afterPropertiesSet();
        // The persisted gates stand up on the first tick that finds a registered portal type,
        // not during boot: a launcher may install its content plugin after the context is up,
        // and this fixture drives the service the way that launcher does.
        service.tickOnce();
        return new Run(engine, tickCollector, dirtyTracker, orderFrames, service);
    }

    private static OcEnginePortal gateType() {
        var gate = new OcEnginePortal(GATE, "the persisted test gate", 0L);
        // The budget the tests stand a gate up with (7) must fit the type's capacity, as a real
        // document's does: the boot tick's regeneration clamps a flow above maxFlow back down.
        gate.setMaxFlow(OcEngineAmounts.natural(20L));
        return gate;
    }

    private static OcEnginePortalInstance gateAt(Run run, long x, long y) {
        for (var gate : run.engine().dimensions().get(0).getPortals()) {
            if (gate.getLocation().getX() == x && gate.getLocation().getY() == y)
                return gate;
        }
        return null;
    }

    // A fast builder unit whose input/output bag carries the whole gate recipe.
    private static OcEngineEntityInstance builder(Run run) {
        var type = new OcEngineEntity("gate-builder", "the gate builder", 0L);
        type.setMaxSpeed(1d);
        var bag = new OcEngineInventory("gate-builder-bag", "the gate builder bag", 0L);
        bag.setInputBus(true);
        bag.setOutputBus(true);
        type.getInventories().add(bag);
        var arm = new OcEngineBuilder("gate-builder-arm", "the gate builder arm", 0L);
        arm.setSpeed(OcGggBigIntegerNumber.of(BigInteger.valueOf(50L)));
        type.getBuilders().add(arm);
        var unit = OcEngineInstances.spawn(run.engine(), type, run.engine().dimensions().get(0), 12, 12);
        ((OcEngineBuilderInstance) unit.getBuilders().get(0)).setOwner(unit);
        run.service().claim(OcServerEngineService.apiId(unit.getId()), OcServerTestSupport.PLAYER);
        return unit;
    }

    private static OcServerApiCommand buildCommand(Run run, OcEngineEntityInstance builder,
            OcEngineBuildRecipe recipe, OcEngineApiLocation site) {
        var stock = (OcEngineInventoryInstance) builder.getInventories().get(0);
        for (var stack : recipe.getInput()) {
            OcEngineInventoryAccess.put(stock, (OcEngineItem) run.engine.registryOf(OcEngineApiItem.class)
                    .get(stack.getType().getNameKey()), OcEngineAmounts.natural(50L));
        }
        var command = new OcServerApiCommand();
        command.setId(1L);
        command.setPlayerId(OcServerTestSupport.PLAYER);
        command.setType(OcServerApiCommandType.BUILD);
        command.setComponentId(OcServerEngineService.apiId(
                ((OcEngineApiBuilderInstance) builder.getBuilders().get(0)).getId()));
        command.setRecipeName(recipe.getNameKey());
        command.setDimensionId(0L);
        command.setX(site.getX() + 0.5);
        command.setY(site.getY() + 0.5);
        return command;
    }

    // The first 2x2 site outwards from (12, 12) the gate recipe may be raised on.
    private static OcEngineApiLocation freeGateSite(Run run, OcEngineBuildRecipe recipe) {
        var dimension = run.engine().dimensions().get(0);
        for (int radius = 0; radius < 24; radius++) {
            for (long dy = -radius; dy <= radius; dy++) {
                for (long dx = -radius; dx <= radius; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dy)) != radius)
                        continue;
                    var site = new OcEngineLocation(dimension, 12L + dx, 12L + dy);
                    if (OcEngineOrderProgressSystem.siteBlockReason(run.engine(), recipe, site) == null)
                        return site;
                }
            }
        }
        throw new AssertionError("no free gate site near the origin");
    }

}
