package io.github.sob1234509876.osa.server.configuration;

import io.github.sob1234509876.osa.server.component.OsaServerPropertyComponent;
import io.github.sob1234509876.osa.server.dao.ftp.OsaServerFtpAvatarDao;
import io.github.sob1234509876.osa.server.dao.ftp.OsaServerFtpProfileResourceDao;
import io.github.sob1234509876.osa.server.service.OsaServerUtilityService;
import io.github.sob1234509876.osftp.configuration.OsftpFtpConfiguration;
import io.github.sob1234509876.osftp.dao.ftp.FtpTemplate;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;

@Data
@NoArgsConstructor
@Configuration
@Import({OsftpFtpConfiguration.class,
        OsaServerSecurityMiscellaneousConfiguration.class})
public class OsaServerFtpConfiguration {

    // The bound property component, declared here the manual-assembly way: the binding
    // annotation on the @Bean method triggers the same yml binding the old component-scan
    // registration did, while the instance itself stays an explicit constructor call (no
    // stereotype, no scanning). The instance initializer inside the component regenerates or
    // restores the JWT key pair exactly as before — the construction path is unchanged, only
    // the registration is explicit.
    @Bean
    @ConfigurationProperties(prefix = "osa.server")
    @NonNull
    public OsaServerPropertyComponent osaServerPropertyComponent() {
        return new OsaServerPropertyComponent();
    }

    @Bean
    @NonNull
    public OsaServerUtilityService osaServerUtilityService(@NonNull OsaServerPropertyComponent osaServerPropertyComponent,
                                                           @NonNull PasswordEncoder passwordEncoder) {
        return new OsaServerUtilityService(osaServerPropertyComponent, passwordEncoder);
    }

    @Bean
    @NonNull
    public OsaServerFtpAvatarDao avatarDao(@NonNull FtpTemplate ftpTemplate,
                                           @NonNull OsaServerUtilityService osaServerUtilityService,
                                           @NonNull OsaServerPropertyComponent osaServerPropertyComponent) {
        return new OsaServerFtpAvatarDao(ftpTemplate, osaServerUtilityService, osaServerPropertyComponent);
    }

    @Bean
    @NonNull
    public OsaServerFtpProfileResourceDao profileResourceDao(@NonNull FtpTemplate ftpTemplate,
                                                             @NonNull OsaServerUtilityService osaServerUtilityService,
                                                             @NonNull OsaServerPropertyComponent osaServerPropertyComponent) {
        return new OsaServerFtpProfileResourceDao(ftpTemplate, osaServerUtilityService, osaServerPropertyComponent);
    }

}
