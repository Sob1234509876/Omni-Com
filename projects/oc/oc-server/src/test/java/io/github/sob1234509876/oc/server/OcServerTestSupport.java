package io.github.sob1234509876.oc.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEnginePlugins;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiEntityRecipe;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommandType;
import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import io.github.sob1234509876.oc.server.dao.ftp.OcServerFtpChunkDao;
import io.github.sob1234509876.oc.server.service.OcServerDirtyTrackerService;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import io.github.sob1234509876.oc.server.service.OcServerEventBusService;
import io.github.sob1234509876.oc.server.service.OcServerOrderFrameService;
import io.github.sob1234509876.oc.server.service.OcServerTickCollectorService;
import io.github.sob1234509876.oc.server.service.OcServerTilePaletteService;

import java.nio.file.Path;
import java.util.List;

// The pure unit test fixture: a real engine with the test content plugin (the former default
// content set, loaded through the real plugin seam) and the real engine service, only the
// Mongo/FTP edges stubbed out and the scheduler tick delayed far beyond the test lifetime so
// tests drive engine.tick() by hand on their own thread.
public final class OcServerTestSupport {

    public static final long PLAYER = 42L;

    private OcServerTestSupport() {
    }

    // The test classpath directory the plugin loading test points the plugin spec's jar at; the
    // Gradle test worker always runs from class directories, never jars.
    static Path testClassesDirectory() {
        try {
            return Path.of(OcServerTestSupport.class.getProtectionDomain().getCodeSource()
                    .getLocation().toURI());
        } catch (Exception e) {
            throw new IllegalStateException("no class directory code source for the test classes", e);
        }
    }

    // The wired engine service plus every stub dao it was built from.
    public static final class Fixture {

        public final OcEngine engine;

        public final OcServerTilePaletteService tilePalette = new OcServerTilePaletteService();

        public final OcServerTestDaos.MapWorldDao worldDao = new OcServerTestDaos.MapWorldDao();

        public final OcServerTestDaos.MapEntityDao entityDao = new OcServerTestDaos.MapEntityDao();

        public final OcServerTestDaos.MapBuildingDao buildingDao = new OcServerTestDaos.MapBuildingDao();
        public final OcServerTestDaos.MapPortalDocDao portalDao = new OcServerTestDaos.MapPortalDocDao();

        public final OcServerTestDaos.MapInstructionDao instructionDao = new OcServerTestDaos.MapInstructionDao();

        public final OcServerTestDaos.MapPlayerDao playerDao = new OcServerTestDaos.MapPlayerDao();

        public final OcServerTickCollectorService tickCollector = new OcServerTickCollectorService();

        public final OcServerOrderFrameService orderFrameService =
                new OcServerOrderFrameService(new OcServerPropertyComponent());

        // Exposed so frame-push tests can attach a session and capture what the tick pushes.
        public final OcServerEventBusService eventBus;

        public final OcServerDirtyTrackerService dirtyTracker;

        public final OcServerEngineService engineService;

        Fixture(long seed, boolean withContent) {
            this(seed, withContent, new OcServerFtpChunkDao());
        }

        Fixture(long seed, boolean withContent, OcServerFtpChunkDao chunkDao) {
            engine = new OcEngine(seed);
            engine.init();

            if (withContent) {
                // The content joins through the real plugin load path (a URLClassLoader over the
                // test class directory), so every fixture exercises exactly what a production
                // plugin spec exercises; onRegister fills the registries the server expects.
                var plugin = OcEnginePlugins.load(testClassesDirectory(), List.of(),
                        OcServerTestContent.PLUGIN_CLASS);
                plugin.onRegister(engine);
            }

            dirtyTracker = new OcServerDirtyTrackerService(tickCollector);
            var properties = new OcServerPropertyComponent();
            properties.setTickRateMillis(1_000_000_000L);
            properties.setSaveIntervalMillis(1_000_000_000L);

            // The snapshot function resolves through this fixture (the engine service field is
            // assigned right after the bus), mirroring the production wiring where the bus calls
            // the engine service's snapshotOfDimension lazily.
            eventBus = new OcServerEventBusService(new ObjectMapper(), this::snapshotOfDimension);

            engineService = new OcServerEngineService(engine, worldDao, entityDao, buildingDao,
                    portalDao,
                    instructionDao, chunkDao, tilePalette, dirtyTracker,
                    tickCollector, orderFrameService, eventBus, properties);
            engineService.afterPropertiesSet();
        }

        private OcServerEventBusService.OcServerDimensionSnapshot snapshotOfDimension(long dimensionId) {
            return new OcServerEventBusService.OcServerDimensionSnapshot(engine.getTick(),
                    engineService.entitiesOfDimension(dimensionId));
        }

        // Spawns one player-type instance and claims it for the player, test thread = engine thread.
        public OcEngineEntityInstance spawnPlayer(long tileX, long tileY) {
            var type = (OcEngineEntity) engine.registryOf(OcEngineApiEntity.class)
                    .get(OcServerEngineService.PLAYER_ENTITY_KEY);
            var instance = OcEngineInstances.spawn(engine, type,
                    engine.dimensions().get(0), tileX, tileY);
            engineService.claim(OcServerEngineService.apiId(instance.getId()), PLAYER);
            return instance;
        }

        // The training recipe that produces the player entity type (TRAIN's test content recipe).
        public OcEngineEntityRecipe playerRecipe() {
            return (OcEngineEntityRecipe) engine.registryOf(OcEngineApiEntityRecipe.class)
                    .get(OcServerTestContent.PLAYER_RECIPE_KEY);
        }

        // One command skeleton with the player and type filled in.
        public OcServerApiCommand command(OcServerApiCommandType type) {
            var command = new OcServerApiCommand();
            command.setId(1L);
            command.setPlayerId(PLAYER);
            command.setType(type);
            command.setCreateTime(0L);
            return command;
        }
    }

    // The standard fixture: content plugin registered, player available.
    public static Fixture fixture() {
        return new Fixture(42L, true);
    }

    // The bare fixture: no content plugin, the engine registries stay empty — the graceful
    // degradation path (player provisioning skips, terrain reads still work).
    public static Fixture bareFixture() {
        return new Fixture(42L, false);
    }

    // The archive fixture: the bare engine wired to the caller's chunk DAO stub, so archive
    // staleness tests can pre-seed the FTP edge without any real FTP.
    public static Fixture archiveFixture(OcServerFtpChunkDao chunkDao) {
        return new Fixture(42L, false, chunkDao);
    }

}
