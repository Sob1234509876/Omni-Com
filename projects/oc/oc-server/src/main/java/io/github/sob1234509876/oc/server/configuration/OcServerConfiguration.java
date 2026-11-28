package io.github.sob1234509876.oc.server.configuration;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Data
@NoArgsConstructor
@Configuration
@Import({OcServerControllerConfiguration.class,
        OcServerSecurityConfiguration.class,
        OcServerWebSocketConfiguration.class})
public class OcServerConfiguration {
}
