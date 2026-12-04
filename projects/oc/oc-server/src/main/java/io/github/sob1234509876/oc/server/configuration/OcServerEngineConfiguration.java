package io.github.sob1234509876.oc.server.configuration;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.server.api.entity.OcApiBuildingDao;
import io.github.sob1234509876.oc.server.api.entity.OcApiEntityDao;
import io.github.sob1234509876.oc.server.api.instruction.OcApiInstructionDao;
import io.github.sob1234509876.oc.server.api.world.OcApiWorld;
import io.github.sob1234509876.oc.server.api.world.OcApiWorldDao;
import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import io.github.sob1234509876.oc.server.dao.ftp.OcServerFtpChunkDao;import io.github.sob1234509876.oc.server.service.OcServerContentService;
import io.github.sob1234509876.oc.server.service.OcServerDirtyTrackerService;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import io.github.sob1234509876.oc.server.service.OcServerEventBusService;
import io.github.sob1234509876.oc.server.service.OcServerOrderFrameService;
import io.github.sob1234509876.oc.server.service.OcServerTickCollectorService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@Data
@NoArgsConstructor
@Configuration
@Import({OcServerContentService.class,
        OcServerDirtyTrackerService.class,
        OcServerOrderFrameService.class,
        OcServerTickCollectorService.class})
public class OcServerEngineConfiguration {

    /**
     * The engine is constructed with the persisted world's seed so a restart regenerates the same
     * terrain; a first run mints a fresh random seed, which the engine service then persists as the
     * world document. The streaming budget ({@code oc.server.maxLoadedChunks}) rides the second
     * constructor argument.
     */
    @Bean
    @NonNull
    public OcEngine ocEngine(@NonNull OcApiWorldDao worldDao, @NonNull OcServerPropertyComponent ocServerPropertyComponent) {
        var seed = worldDao.findById(ocServerPropertyComponent.getWorldId())
                .map(OcApiWorld::getSeed)
                .orElseGet(() -> ThreadLocalRandom.current().nextLong());

        log.info("Constructed the engine with seed {} and maxLoadedChunks {}", seed,
                ocServerPropertyComponent.getMaxLoadedChunks());
        return new OcEngine(seed, ocServerPropertyComponent.getMaxLoadedChunks());
    }

    /**
     * Wired by hand instead of through an {@code @Import} because the service carries both a
     * {@code @NoArgsConstructor} and a {@code @RequiredArgsConstructor} (the repo's bean style);
     * Spring would pick the no-args one and leave every dependency null.
     */
    @Bean
    @NonNull
    public OcServerEngineService ocServerEngineService(@NonNull OcEngine engine,
                                                       @NonNull OcApiWorldDao worldDao,
                                                       @NonNull OcApiEntityDao entityDao,
                                                       @NonNull OcApiBuildingDao buildingDao,
                                                       @NonNull OcApiInstructionDao instructionDao,
                                                       @NonNull OcServerFtpChunkDao chunkDao,
                                                       @NonNull OcServerContentService contentService,
                                                       @NonNull OcServerDirtyTrackerService dirtyTracker,
                                                       @NonNull OcServerTickCollectorService tickCollector,
                                                       @NonNull OcServerOrderFrameService orderFrameService,
                                                       @NonNull OcServerEventBusService eventBusService,
                                                       @NonNull OcServerPropertyComponent ocServerPropertyComponent) {
        return new OcServerEngineService(engine, worldDao, entityDao, buildingDao, instructionDao,
                chunkDao, contentService, dirtyTracker, tickCollector, orderFrameService,
                eventBusService, ocServerPropertyComponent);
    }

}
