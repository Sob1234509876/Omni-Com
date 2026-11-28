package io.github.sob1234509876.oc.server.configuration;

import io.github.sob1234509876.oc.server.controller.OcServerCommandController;
import io.github.sob1234509876.oc.server.controller.OcServerReadController;
import io.github.sob1234509876.oc.server.service.OcServerCommandService;
import io.github.sob1234509876.oc.server.service.OcServerReadService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Slf4j
@Data
@NoArgsConstructor
@Configuration
@Import(OcServerServiceConfiguration.class)
public class OcServerControllerConfiguration {

    @Bean
    @NonNull
    public OcServerReadController ocServerReadController(@NonNull OcServerReadService ocServerReadService) {
        return new OcServerReadController(ocServerReadService);
    }

    @Bean
    @NonNull
    public OcServerCommandController ocServerCommandController(@NonNull OcServerCommandService ocServerCommandService) {
        return new OcServerCommandController(ocServerCommandService);
    }

}
