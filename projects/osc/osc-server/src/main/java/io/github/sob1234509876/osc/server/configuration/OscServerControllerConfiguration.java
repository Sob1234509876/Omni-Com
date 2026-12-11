package io.github.sob1234509876.osc.server.configuration;

import io.github.sob1234509876.osc.server.controller.OscServerCreateController;
import io.github.sob1234509876.osc.server.controller.OscServerDeleteController;
import io.github.sob1234509876.osc.server.controller.OscServerReadController;
import io.github.sob1234509876.osc.server.controller.OscServerUpdateController;
import io.github.sob1234509876.osc.server.service.OscServerChatUserService;
import io.github.sob1234509876.osc.server.service.OscServerCreateService;
import io.github.sob1234509876.osc.server.service.OscServerDeleteService;
import io.github.sob1234509876.osc.server.service.OscServerReadService;
import io.github.sob1234509876.osc.server.service.OscServerUpdateService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Data
@NoArgsConstructor
@Configuration
@Import(OscServerServiceConfiguration.class)
public class OscServerControllerConfiguration {

    @Bean
    @NonNull
    public OscServerReadController oscServerReadController(@NonNull OscServerReadService oscServerReadService,
                                                           @NonNull OscServerChatUserService oscServerChatUserService) {
        return new OscServerReadController(oscServerReadService, oscServerChatUserService);
    }

    @Bean
    @NonNull
    public OscServerCreateController oscServerCreateController(@NonNull OscServerCreateService oscServerCreateService,
                                                               @NonNull OscServerChatUserService oscServerChatUserService) {
        return new OscServerCreateController(oscServerCreateService, oscServerChatUserService);
    }

    @Bean
    @NonNull
    public OscServerUpdateController oscServerUpdateController(@NonNull OscServerUpdateService oscServerUpdateService,
                                                               @NonNull OscServerChatUserService oscServerChatUserService) {
        return new OscServerUpdateController(oscServerUpdateService, oscServerChatUserService);
    }

    @Bean
    @NonNull
    public OscServerDeleteController oscServerDeleteController(@NonNull OscServerDeleteService oscServerDeleteService,
                                                               @NonNull OscServerChatUserService oscServerChatUserService) {
        return new OscServerDeleteController(oscServerDeleteService, oscServerChatUserService);
    }

}
