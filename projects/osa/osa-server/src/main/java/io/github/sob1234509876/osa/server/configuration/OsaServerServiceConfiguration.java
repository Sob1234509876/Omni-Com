package io.github.sob1234509876.osa.server.configuration;

import io.github.sob1234509876.osa.api.OsaApiAvatarDao;
import io.github.sob1234509876.osa.api.OsaApiUserDao;
import io.github.sob1234509876.osa.server.component.OsaServerPropertyComponent;
import io.github.sob1234509876.osa.server.dao.ftp.OsaServerFtpProfileResourceDao;
import io.github.sob1234509876.osa.server.dao.mongo.OsaServerVerificationCodeDao;
import io.github.sob1234509876.osa.server.service.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

@Data
@NoArgsConstructor
@Configuration
@Import({OsaServerFtpConfiguration.class,
        OsaServerMongoConfiguration.class})
public class OsaServerServiceConfiguration {

    @Bean
    @NonNull
    public OsaServerCreateService osaServerCreateService(@NonNull OsaApiUserDao userDao, @NonNull OsaApiAvatarDao avatarDao,
                                                         @NonNull OsaServerUtilityService osaServerUtilityService,
                                                         @NonNull OsaServerVerificationCodeDao osaServerVerificationCodeDao,
                                                         @NonNull OsaServerMailService osaServerMailService) {
        return new OsaServerCreateService(userDao, avatarDao, osaServerUtilityService, osaServerVerificationCodeDao, osaServerMailService);
    }

    @Bean
    @NonNull
    public OsaServerReadService osaServerReadService(@NonNull OsaApiUserDao userDao, @NonNull OsaApiAvatarDao avatarDao,
                                                     @NonNull OsaServerFtpProfileResourceDao profileResourceDao,
                                                     @NonNull OsaServerUtilityService osaServerUtilityService) {
        return new OsaServerReadService(userDao, avatarDao, profileResourceDao, osaServerUtilityService);
    }

    @Bean
    @NonNull
    public OsaServerUpdateService osaServerUpdateService(@NonNull OsaApiUserDao userDao, @NonNull OsaApiAvatarDao avatarDao,
                                                         @NonNull OsaServerFtpProfileResourceDao profileResourceDao,
                                                         @NonNull OsaServerUtilityService osaServerUtilityService,
                                                         @NonNull PasswordEncoder passwordEncoder) {
        return new OsaServerUpdateService(userDao, avatarDao, profileResourceDao, osaServerUtilityService, passwordEncoder);
    }

    @Bean
    @NonNull
    public OsaServerDeleteService osaServerDeleteService(@NonNull OsaApiUserDao userDao, @NonNull OsaApiAvatarDao avatarDao,
                                                         @NonNull OsaServerFtpProfileResourceDao profileResourceDao,
                                                         @NonNull PasswordEncoder passwordEncoder) {
        return new OsaServerDeleteService(userDao, avatarDao, profileResourceDao, passwordEncoder);
    }

    @Bean
    @NonNull
    public OsaServerLoginService osaServerLoginService(@NonNull UserDetailsService userDetailsService,
                                                       @NonNull OsaServerPropertyComponent osaServerPropertyComponent) {
        return new OsaServerLoginService(userDetailsService, osaServerPropertyComponent);
    }

    @Bean
    @NonNull
    public OsaServerMailService osaServerMailService(@NonNull ObjectProvider<JavaMailSender> javaMailSender) {
        return new OsaServerMailService(javaMailSender);
    }

    @Bean
    @NonNull
    public OsaServerWellKnownService osaServerWellKnownService(@NonNull OsaServerPropertyComponent osaServerPropertyComponent) {
        return new OsaServerWellKnownService(osaServerPropertyComponent);
    }
}
