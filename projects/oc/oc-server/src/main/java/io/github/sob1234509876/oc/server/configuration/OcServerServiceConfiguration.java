package io.github.sob1234509876.oc.server.configuration;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommandDao;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayerDao;
import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import io.github.sob1234509876.oc.server.service.OcServerCommandService;
import io.github.sob1234509876.oc.server.service.OcServerCreativeService;
import io.github.sob1234509876.oc.server.service.OcServerContentService;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import io.github.sob1234509876.oc.server.service.OcServerEventBusService;
import io.github.sob1234509876.oc.server.service.OcServerOsaJwksService;
import io.github.sob1234509876.oc.server.service.OcServerPlayerService;
import io.github.sob1234509876.oc.server.service.OcServerReadService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Lazy;

@Data
@NoArgsConstructor
@Configuration
@Import({OcServerFtpConfiguration.class,
        OcServerMongoConfiguration.class,
        OcServerEngineConfiguration.class})
public class OcServerServiceConfiguration {

    // The Boot-visible mapper: defining it here backs the auto-configuration off and every
    // consumer (the event bus serializer, the controller request/response binding) gets one
    // mapper. Quantity values travel as plain decimal strings on the DTOs, so no custom module
    // is needed.
    @Bean
    @NonNull
    public ObjectMapper objectMapper() {
        return new ObjectMapper();
    }

    @Bean
    @NonNull
    public OcServerOsaJwksService ocServerOsaJwksService(@NonNull OcServerPropertyComponent ocServerPropertyComponent) {
        return new OcServerOsaJwksService(ocServerPropertyComponent);
    }

    // The snapshot supplier rides in as a constructor argument, bound to the engine service's
    // snapshotOfDimension — but through a @Lazy proxy, because the engine service's constructor
    // needs this event bus (pushFrames) and an eager reference would be a construction cycle.
    // The proxy defers the first resolution to the first subscribe frame, when both beans exist.
    @Bean
    @NonNull
    public OcServerEventBusService ocServerEventBusService(@NonNull ObjectMapper objectMapper,
                                                           @Lazy @NonNull OcServerEngineService ocServerEngineService) {
        return new OcServerEventBusService(objectMapper, ocServerEngineService::snapshotOfDimension);
    }

    @Bean
    @NonNull
    public OcServerReadService ocServerReadService(@NonNull OcServerEngineService ocServerEngineService) {
        return new OcServerReadService(ocServerEngineService);
    }

    @Bean
    @NonNull
    public OcServerContentService ocServerContentService(@NonNull OcEngine engine) {
        return new OcServerContentService(engine);
    }

    @Bean
    @NonNull
    public OcServerPlayerService ocServerPlayerService(@NonNull OcServerApiPlayerDao playerDao,
                                                       @NonNull OcServerEngineService ocServerEngineService) {
        return new OcServerPlayerService(playerDao, ocServerEngineService);
    }

    @Bean
    @NonNull
    public OcServerCommandService ocServerCommandService(@NonNull OcServerEngineService ocServerEngineService,
                                                         @NonNull OcServerApiCommandDao commandDao) {
        return new OcServerCommandService(ocServerEngineService, commandDao);
    }

    @Bean
    @NonNull
    public OcServerCreativeService ocServerCreativeService(@NonNull OcServerEngineService ocServerEngineService) {
        return new OcServerCreativeService(ocServerEngineService);
    }

}
