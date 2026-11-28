package io.github.sob1234509876.oc.server.configuration;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.server.api.world.OcApiWorld;
import io.github.sob1234509876.oc.server.api.world.OcApiWorldDao;
import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import io.github.sob1234509876.oc.server.service.OcServerContentService;
import io.github.sob1234509876.oc.server.service.OcServerDirtyTrackerService;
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
        OcServerTickCollectorService.class})
public class OcServerEngineConfiguration {

    /**
     * The engine is constructed with the persisted world's seed so a restart regenerates the same
     * terrain; a first run mints a fresh random seed, which the engine service then persists as the
     * world document.
     */
    @Bean
    @NonNull
    public OcEngine ocEngine(@NonNull OcApiWorldDao worldDao, @NonNull OcServerPropertyComponent ocServerPropertyComponent) {
        var seed = worldDao.findById(ocServerPropertyComponent.getWorldId())
                .map(OcApiWorld::getSeed)
                .orElseGet(() -> ThreadLocalRandom.current().nextLong());

        log.info("Constructed the engine with seed {}", seed);
        return new OcEngine(seed);
    }

}
