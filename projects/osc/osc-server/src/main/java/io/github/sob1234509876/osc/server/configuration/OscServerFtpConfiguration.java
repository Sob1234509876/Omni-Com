package io.github.sob1234509876.osc.server.configuration;

import io.github.sob1234509876.osc.server.component.OscServerPropertyComponent;
import io.github.sob1234509876.osftp.configuration.OsftpFtpConfiguration;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Data
@NoArgsConstructor
@Configuration
@Import(OsftpFtpConfiguration.class)
public class OscServerFtpConfiguration {

    // The bound property component, declared here the manual-assembly way: the binding
    // annotation on the @Bean method triggers the same yml binding the old component-scan
    // registration did, while the instance itself stays an explicit constructor call (no
    // stereotype, no scanning).
    @Bean
    @ConfigurationProperties(prefix = "osc.server")
    @NonNull
    public OscServerPropertyComponent oscServerPropertyComponent() {
        return new OscServerPropertyComponent();
    }

}
