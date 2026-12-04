package io.github.sob1234509876.oc.server.configuration;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.server.api.command.OcApiCommandDao;
import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import io.github.sob1234509876.oc.server.service.OcServerCommandService;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import io.github.sob1234509876.oc.server.service.OcServerEventBusService;
import io.github.sob1234509876.oc.server.service.OcServerNaturalNumberModule;
import io.github.sob1234509876.oc.server.service.OcServerOsaJwksService;
import io.github.sob1234509876.oc.server.service.OcServerReadService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Data
@NoArgsConstructor
@Configuration
@Import({OcServerFtpConfiguration.class,
        OcServerMongoConfiguration.class,
        OcServerEngineConfiguration.class})
public class OcServerServiceConfiguration {

    /**
     * The Boot-visible mapper: defining it here backs the auto-configuration off and every
     * consumer (the event bus serializer, the controller request/response binding) gets one mapper
     * that speaks the Natural spelling through {@link OcServerNaturalNumberModule}.
     */
    @Bean
    @NonNull
    public ObjectMapper objectMapper() {
        return new ObjectMapper().registerModule(OcServerNaturalNumberModule.INSTANCE);
    }

    @Bean
    @NonNull
    public OcServerOsaJwksService ocServerOsaJwksService(@NonNull OcServerPropertyComponent ocServerPropertyComponent) {
        return new OcServerOsaJwksService(ocServerPropertyComponent);
    }

    @Bean
    @NonNull
    public OcServerEventBusService ocServerEventBusService(@NonNull ObjectMapper objectMapper) {
        return new OcServerEventBusService(objectMapper);
    }

    @Bean
    @NonNull
    public OcServerReadService ocServerReadService(@NonNull OcServerEngineService ocServerEngineService) {
        return new OcServerReadService(ocServerEngineService);
    }

    @Bean
    @NonNull
    public OcServerCommandService ocServerCommandService(@NonNull OcServerEngineService ocServerEngineService,
                                                         @NonNull OcApiCommandDao commandDao) {
        return new OcServerCommandService(ocServerEngineService, commandDao);
    }

}
