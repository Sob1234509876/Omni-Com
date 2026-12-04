package io.github.sob1234509876.oc.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.server.api.command.OcApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcApiCommandType;
import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import io.github.sob1234509876.oc.server.dao.ftp.OcServerFtpChunkDao;
import io.github.sob1234509876.oc.server.service.OcServerContentService;
import io.github.sob1234509876.oc.server.service.OcServerDirtyTrackerService;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import io.github.sob1234509876.oc.server.service.OcServerEventBusService;
import io.github.sob1234509876.oc.server.service.OcServerOrderFrameService;
import io.github.sob1234509876.oc.server.service.OcServerTickCollectorService;

/**
 * The pure unit test fixture: a real engine with the real default content set and the real engine
 * service, only the Mongo/FTP edges stubbed out and the scheduler tick delayed far beyond the test
 * lifetime so tests drive {@code engine.tick()} by hand on their own thread.
 */
public final class OcServerTestSupport {

    public static final long PLAYER = 42L;

    private OcServerTestSupport() {
    }

    /** The wired engine service plus every stub dao it was built from. */
    public static final class Fixture {

        public final OcEngine engine;

        public final OcServerContentService contentService = new OcServerContentService();

        public final OcServerTestDaos.MapWorldDao worldDao = new OcServerTestDaos.MapWorldDao();

        public final OcServerTestDaos.MapEntityDao entityDao = new OcServerTestDaos.MapEntityDao();

        public final OcServerTestDaos.MapBuildingDao buildingDao = new OcServerTestDaos.MapBuildingDao();

        public final OcServerTestDaos.MapInstructionDao instructionDao = new OcServerTestDaos.MapInstructionDao();

        public final OcServerTestDaos.MapPlayerDao playerDao = new OcServerTestDaos.MapPlayerDao();

        public final OcServerTickCollectorService tickCollector = new OcServerTickCollectorService();

        public final OcServerOrderFrameService orderFrameService =
                new OcServerOrderFrameService(new OcServerPropertyComponent());

        public final OcServerDirtyTrackerService dirtyTracker;

        public final OcServerEngineService engineService;

        Fixture(long seed) {
            engine = new OcEngine(seed);
            engine.init();
            contentService.registerDefaultContent(engine);

            dirtyTracker = new OcServerDirtyTrackerService(tickCollector);
            var properties = new OcServerPropertyComponent();
            properties.setTickRateMillis(1_000_000_000L);
            properties.setSaveIntervalMillis(1_000_000_000L);

            engineService = new OcServerEngineService(engine, worldDao, entityDao, buildingDao,
                    instructionDao, new OcServerFtpChunkDao(), contentService, dirtyTracker,
                    tickCollector, orderFrameService,
                    new OcServerEventBusService(new ObjectMapper()), properties);
            engineService.afterPropertiesSet();
        }

        /** Spawns one avatar-type instance and claims it for the player, test thread = engine thread. */
        public OcEngineEntityInstance spawnAvatar(long tileX, long tileY) {
            var instance = OcEngineInstances.spawn(engine, contentService.avatarType(engine),
                    engine.dimensions().get(0), tileX, tileY);
            engineService.claim(OcServerEngineService.apiId(instance.getId()), PLAYER);
            return instance;
        }

        /** One command skeleton with the player and type filled in. */
        public OcApiCommand command(OcApiCommandType type) {
            var command = new OcApiCommand();
            command.setId(1L);
            command.setPlayerId(PLAYER);
            command.setType(type);
            command.setCreateTime(0L);
            return command;
        }
    }

    public static Fixture fixture() {
        return new Fixture(42L);
    }

}
