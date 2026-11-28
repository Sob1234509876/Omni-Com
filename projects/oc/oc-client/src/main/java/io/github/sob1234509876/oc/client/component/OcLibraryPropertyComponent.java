package io.github.sob1234509876.oc.client.component;

import io.github.sob1234509876.oc.client.api.OcLibraryProperty;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration-properties default of {@link OcLibraryProperty}, bound to the
 * {@code oc.client} prefix. Defaults point at a stock oc-server on port 8082.
 */
@Slf4j
@Data
@NoArgsConstructor
@ConfigurationProperties(prefix = "oc.client")
@Component
public class OcLibraryPropertyComponent implements OcLibraryProperty {

    private String baseUri = "http://localhost:8082";

    private String pathPrefix = "";

    private String eventBusPath = "/private/event-bus";

    private int reconnectDelay = 3000;

    {
        log.info("Constructed {}", this);
    }

}
