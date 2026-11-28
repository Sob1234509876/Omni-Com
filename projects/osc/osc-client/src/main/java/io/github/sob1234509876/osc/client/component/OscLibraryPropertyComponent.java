package io.github.sob1234509876.osc.client.component;

import io.github.sob1234509876.osc.client.api.OscLibraryProperty;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration-properties default of {@link OscLibraryProperty}, bound to the
 * {@code osc.client} prefix. Defaults point at a stock osc-server on port 8081 (the same
 * defaults the Vite dev proxy of the web-client targets).
 */
@Slf4j
@Data
@NoArgsConstructor
@ConfigurationProperties(prefix = "osc.client")
@Component
public class OscLibraryPropertyComponent implements OscLibraryProperty {

    private String baseUri = "http://localhost:8081";

    private String pathPrefix = "";

    private String eventBusPath = "/private/event-bus";

    private int reconnectDelay = 3000;

    {
        log.info("Constructed {}", this);
    }

}
