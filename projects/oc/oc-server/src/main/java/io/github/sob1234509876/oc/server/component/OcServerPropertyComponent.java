package io.github.sob1234509876.oc.server.component;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Slf4j
@Data
@NoArgsConstructor
@ConfigurationProperties(prefix = "oc.server")
@Component
public class OcServerPropertyComponent {

    public static final String JWKS_PATH = "/.well-known/jwks.json";

    /** Base URI of the OSA authentication server the JWKS keys are pulled from. */
    private String osaBaseUri = "http://localhost:8080";

    /** Fixed delay between two engine simulation ticks. */
    private long tickRateMillis = 100;

    /** Fixed delay between two persistence passes over the dirty sets and loaded chunk tiles. */
    private long saveIntervalMillis = 30000;

    /** FTP directory prefix every chunk tile file lives under. */
    private String chunkFtpPathPrefix = "oc-chunk";

    /** Maximum number of entity change lines one websocket entity-update frame carries. */
    private int snapshotBatchSize = 128;

    /** Id of the single default world document the engine maps onto. */
    private String worldId = "default";
}
