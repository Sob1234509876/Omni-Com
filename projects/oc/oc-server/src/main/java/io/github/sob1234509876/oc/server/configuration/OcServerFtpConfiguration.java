package io.github.sob1234509876.oc.server.configuration;

import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import io.github.sob1234509876.oc.server.dao.ftp.OcServerFtpChunkDao;
import io.github.sob1234509876.osftp.configuration.OsftpFtpConfiguration;
import io.github.sob1234509876.osftp.dao.ftp.FtpTemplate;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Slf4j
@Data
@NoArgsConstructor
@Configuration
@Import({OcServerPropertyComponent.class,
        OsftpFtpConfiguration.class})
public class OcServerFtpConfiguration {

    @Bean
    @NonNull
    public OcServerFtpChunkDao ocServerFtpChunkDao(@NonNull FtpTemplate ftpTemplate,
                                                   @NonNull OcServerPropertyComponent ocServerPropertyComponent) {
        return new OcServerFtpChunkDao(ftpTemplate, ocServerPropertyComponent);
    }

}
