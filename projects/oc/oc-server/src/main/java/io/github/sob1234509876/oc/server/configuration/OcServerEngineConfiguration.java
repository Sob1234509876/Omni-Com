package io.github.sob1234509876.oc.server.configuration;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEnginePlugins;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiBuildingDao;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiPortalDocDao;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntityDao;
import io.github.sob1234509876.oc.server.api.instruction.OcServerApiInstructionDao;
import io.github.sob1234509876.oc.server.api.world.OcServerApiWorld;
import io.github.sob1234509876.oc.server.api.world.OcServerApiWorldDao;
import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import io.github.sob1234509876.oc.server.dao.ftp.OcServerFtpChunkDao;
import io.github.sob1234509876.oc.server.service.OcServerDirtyTrackerService;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import io.github.sob1234509876.oc.server.service.OcServerEventBusService;
import io.github.sob1234509876.oc.server.service.OcServerOrderFrameService;
import io.github.sob1234509876.oc.server.service.OcServerPluginFolderScanner;
import io.github.sob1234509876.oc.server.service.OcServerTickCollectorService;
import io.github.sob1234509876.oc.server.service.OcServerTilePaletteService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.ConfigurableApplicationContext;

import java.nio.file.Path;
import java.util.concurrent.ThreadLocalRandom;

// Every bean of the engine side is declared here as an explicit @Bean method — no stereotype
// annotations and no class @Imports. The imports went away with the same reasoning that moved
// the engine service onto its @Bean method below: an @Import-ed class carries no constructor
// argument, so Spring picked the no-args constructor whenever the class had several (the dirty
// tracker's null tickCollector incident) and there was no way to see the wiring at one place.
@Slf4j
@Data
@NoArgsConstructor
@Configuration
public class OcServerEngineConfiguration {

    // The engine is constructed with the persisted world's seed so a restart regenerates the same
    // terrain; a first run mints a fresh random seed, which the engine service then persists as the
    // world document. The streaming budget (oc.server.maxLoadedChunks) rides the second
    // constructor argument. init() runs here (not in the engine service) so the content plugins
    // below find their empty registries; the classic default content is gone from the server —
    // plugins provide it now. A plugin that cannot be loaded (missing jar, unknown class, no
    // OcEnginePlugin implementation) fails the start loudly: a silently missing content set is a
    // worse failure mode than a failed boot. The install order matters — plugins register before
    // the engine service's afterPropertiesSet restores instructions, so restored instructions see
    // plugin content.
    //
    // Plugins reach the engine through two coexisting channels: the oc.server.plugins-folder
    // drop zone (every jar with an Oc-Engine-Plugin-Class manifest attribute installs, the
    // folder's remaining jars ride along as shared dependencies; a missing folder skips
    // silently) and the explicit oc.server.plugins[i] yml list below (kept verbatim for
    // curated deployments that spell out each jar, class name and dependencies). The folder
    // scan runs first and the curated list second, so a mixed deployment gets a fixed,
    // predictable registration order with the curated entries landing last.
    @Bean
    @NonNull
    public OcEngine ocEngine(@NonNull OcServerApiWorldDao worldDao,
                             @NonNull OcServerPropertyComponent ocServerPropertyComponent,
                             @NonNull ConfigurableApplicationContext context) {
        var seed = worldDao.findById(ocServerPropertyComponent.getWorldId())
                .map(OcServerApiWorld::getSeed)
                .orElseGet(() -> ThreadLocalRandom.current().nextLong());

        log.info("Constructed the engine with seed {} and maxLoadedChunks {}", seed,
                ocServerPropertyComponent.getMaxLoadedChunks());
        var engine = new OcEngine(seed, ocServerPropertyComponent.getMaxLoadedChunks());
        engine.init();

        var scanned = OcServerPluginFolderScanner.installAll(
                Path.of(ocServerPropertyComponent.getPluginsFolder()), engine, context);
        if (!scanned.isEmpty()) {
            log.info("Installed {} content plugin(s) from the {} folder", scanned.size(),
                    ocServerPropertyComponent.getPluginsFolder());
        }

        for (var spec : ocServerPropertyComponent.getPlugins()) {
            OcEnginePlugins.install(engine, context, Path.of(spec.getJar()),
                    spec.getDependencies().stream().map(Path::of).toList(), spec.getClassName());
            log.info("Installed the content plugin {} from {}", spec.getClassName(), spec.getJar());
        }

        return engine;
    }

    // Wired by hand instead of through an @Import because the service carries both a
    // @NoArgsConstructor and a @RequiredArgsConstructor (the repo's bean style); Spring would pick
    // the no-args one and leave every dependency null.
    @Bean
    @NonNull
    public OcServerEngineService ocServerEngineService(@NonNull OcEngine engine,
                                                       @NonNull OcServerApiWorldDao worldDao,
                                                       @NonNull OcServerApiEntityDao entityDao,
                                                       @NonNull OcServerApiBuildingDao buildingDao,
                                                       @NonNull OcServerApiPortalDocDao portalDao,
                                                       @NonNull OcServerApiInstructionDao instructionDao,
                                                       @NonNull OcServerFtpChunkDao chunkDao,
                                                       @NonNull OcServerTilePaletteService tilePaletteService,
                                                       @NonNull OcServerDirtyTrackerService dirtyTracker,
                                                       @NonNull OcServerTickCollectorService tickCollector,
                                                       @NonNull OcServerOrderFrameService orderFrameService,
                                                       @NonNull OcServerEventBusService eventBusService,
                                                       @NonNull OcServerPropertyComponent ocServerPropertyComponent) {
        return new OcServerEngineService(engine, worldDao, entityDao, buildingDao, portalDao, instructionDao,
                chunkDao, tilePaletteService, dirtyTracker, tickCollector, orderFrameService,
                eventBusService, ocServerPropertyComponent);
    }

    @Bean
    @NonNull
    public OcServerTickCollectorService ocServerTickCollectorService() {
        return new OcServerTickCollectorService();
    }

    @Bean
    @NonNull
    // Deliberately takes the collector as a constructor argument: the tracker is the one bean
    // whose class used to carry a no-args constructor beside the real one, and Spring's
    // constructor resolution for @Import-ed classes picked the empty one — tickCollector stayed
    // null and the first fresh chunk NPE'd the whole tick loop. The explicit call makes the
    // wiring impossible to mis-pick.
    public OcServerDirtyTrackerService ocServerDirtyTrackerService(@NonNull OcServerTickCollectorService tickCollector) {
        return new OcServerDirtyTrackerService(tickCollector);
    }

    @Bean
    @NonNull
    public OcServerTilePaletteService ocServerTilePaletteService() {
        return new OcServerTilePaletteService();
    }

    @Bean
    @NonNull
    public OcServerOrderFrameService ocServerOrderFrameService(@NonNull OcServerPropertyComponent ocServerPropertyComponent) {
        return new OcServerOrderFrameService(ocServerPropertyComponent);
    }

}
