package io.github.sob1234509876.osa.client.component;

import io.github.sob1234509876.osa.client.api.OsaLibraryProperty;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Default {@link OsaLibraryProperty}: binds {@code osa.client.base-uri} and
 * {@code osa.client.timeout}, pointing at a locally started osa-server out of the box.
 */
@Slf4j
@Data
@NoArgsConstructor
@ConfigurationProperties(prefix = "osa.client")
@Component
public class OsaLibraryPropertyComponent implements OsaLibraryProperty {

    private String baseUri = "http://localhost:8080";

    private int timeout = 20000;

    {
        log.info("Constructed {}", this);
    }
}
