package io.github.sob1234509876.osc.server.component;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@NoArgsConstructor
@ConfigurationProperties(prefix = "osc.server")
@Component
public class OscServerPropertyComponent {

    public static final String JWKS_PATH = "/.well-known/jwks.json";

    // OSA's username search after the controller-path namespacing (the pre-namespacing
    // /public/user/search stopped existing when OSA's mappings moved under /public/osa).
    public static final String USER_SEARCH_PATH = "/public/osa/user/search";

    private long messagePageSize = 64;

    private String osaBaseUri = "http://localhost:8080";

    private String fileFtpPathPrefix = "osc-file";
}
