package io.github.sob1234509876.oc.server.configuration;

import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import io.github.sob1234509876.oc.server.dao.ftp.OcServerFtpChunkDao;
import io.github.sob1234509876.osftp.configuration.OsftpFtpConfiguration;
import io.github.sob1234509876.osftp.dao.ftp.FtpTemplate;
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
public class OcServerFtpConfiguration {

    // The bound property component, declared here the manual-assembly way: the binding
    // annotation on the @Bean method triggers the same yml binding the old component-scan
    // registration did, while the instance itself stays an explicit constructor call (no
    // stereotype, no scanning). Every configuration of this module reaches the instance
    // through this single bean.
    @Bean
    @ConfigurationProperties(prefix = "oc.server")
    @NonNull
    public OcServerPropertyComponent ocServerPropertyComponent() {
        return new OcServerPropertyComponent();
    }

    @Bean
    @NonNull
    public OcServerFtpChunkDao ocServerFtpChunkDao(@NonNull FtpTemplate ftpTemplate,
                                                   @NonNull OcServerPropertyComponent ocServerPropertyComponent) {
        return new OcServerFtpChunkDao(ftpTemplate, ocServerPropertyComponent);
    }

}
