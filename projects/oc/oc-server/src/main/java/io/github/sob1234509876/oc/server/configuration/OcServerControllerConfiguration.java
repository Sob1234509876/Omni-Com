package io.github.sob1234509876.oc.server.configuration;

import io.github.sob1234509876.oc.server.controller.OcServerCommandController;
import io.github.sob1234509876.oc.server.controller.OcServerContentController;
import io.github.sob1234509876.oc.server.controller.OcServerCreativeController;
import io.github.sob1234509876.oc.server.controller.OcServerReadController;
import io.github.sob1234509876.oc.server.service.OcServerCommandService;
import io.github.sob1234509876.oc.server.service.OcServerContentService;
import io.github.sob1234509876.oc.server.service.OcServerCreativeService;
import io.github.sob1234509876.oc.server.service.OcServerPlayerService;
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
@Import(OcServerServiceConfiguration.class)
public class OcServerControllerConfiguration {

    @Bean
    @NonNull
    public OcServerReadController ocServerReadController(@NonNull OcServerReadService ocServerReadService,
                                                         @NonNull OcServerPlayerService ocServerPlayerService) {
        return new OcServerReadController(ocServerReadService, ocServerPlayerService);
    }

    @Bean
    @NonNull
    public OcServerCommandController ocServerCommandController(@NonNull OcServerCommandService ocServerCommandService,
                                                               @NonNull OcServerPlayerService ocServerPlayerService) {
        return new OcServerCommandController(ocServerCommandService, ocServerPlayerService);
    }

    @Bean
    @NonNull
    public OcServerContentController ocServerContentController(@NonNull OcServerContentService ocServerContentService) {
        return new OcServerContentController(ocServerContentService);
    }

    @Bean
    @NonNull
    public OcServerCreativeController ocServerCreativeController(@NonNull OcServerCreativeService ocServerCreativeService,
                                                                 @NonNull OcServerPlayerService ocServerPlayerService) {
        return new OcServerCreativeController(ocServerCreativeService, ocServerPlayerService);
    }

}
