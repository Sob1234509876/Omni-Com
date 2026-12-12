package io.github.sob1234509876.osa.server.configuration;

import io.github.sob1234509876.osa.api.OsaApiUserDao;
import io.github.sob1234509876.osa.server.component.OsaServerPropertyComponent;
import io.github.sob1234509876.osa.server.security.DaoUserDetailsService;
import io.github.sob1234509876.osa.server.security.filter.OsaServerJwtFilter;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Data
@NoArgsConstructor
@Configuration
@Import({OsaServerMongoConfiguration.class,
        OsaServerServiceConfiguration.class})
public class OsaServerSecurityConfiguration {

    public static final String ROLE_ADMIN = "ADMIN";

    @Bean
    @NonNull
    // OSA's chain and JWT filter are the priority pair of the family. They register
    // unconditionally, while the OC and OSC ones back off through @ConditionalOnMissingBean as
    // soon as this configuration was processed before theirs; OSA is the issuer, so its filter
    // verifies locally and spares a merged context the JWKS self-call. The price is a processing
    // order contract: a context hosting several servers (oc-plugin-test's OcPluginDevServer) must
    // import OSA first. Read last, OSA would still register its pair next to the first server's
    // one, and a context holding two of either never starts.
    public SecurityFilterChain osaServerSecurityFilterChain(@NonNull HttpSecurity httpSecurity, @NonNull OsaServerJwtFilter osaServerJwtFilter) throws Exception {
        httpSecurity.authorizeHttpRequests(authorizationManagerRequestMatcherRegistry -> authorizationManagerRequestMatcherRegistry.requestMatchers(HttpMethod.OPTIONS, "/**")
                        .permitAll()
                        .requestMatchers("/admin/**")
                        .hasRole(ROLE_ADMIN)
                        .requestMatchers("/private/**")
                        .authenticated()
                        .requestMatchers("/public/**")
                        .permitAll()
                        .requestMatchers("/.well-known/**")
                        .permitAll()
                        .requestMatchers("/anonymous/**")
                        .anonymous()
                        .requestMatchers("/error")
                        .permitAll())
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .rememberMe(AbstractHttpConfigurer::disable)
                .csrf(AbstractHttpConfigurer::disable)
                .cors(httpSecurityCorsConfigurer -> {
                    var cfg = new CorsConfiguration();

                    cfg.setAllowedMethods(List.of("*"));
                    cfg.setAllowedOrigins(List.of("*"));
                    cfg.setAllowedHeaders(List.of("*"));
                    // The shared error contract rides on the description header. A merged context
                    // serves the OC and OSC faces behind this chain too, and their clients read
                    // that header on every failure, so it has to be CORS-exposed like in their own
                    // chains.
                    cfg.setExposedHeaders(List.of("description"));

                    var src = new UrlBasedCorsConfigurationSource();
                    src.registerCorsConfiguration("/**", cfg);

                    httpSecurityCorsConfigurer.configurationSource(src);
                })
                .addFilterBefore(osaServerJwtFilter, UsernamePasswordAuthenticationFilter.class);

        return httpSecurity.build();
    }

    @Bean
    @NonNull
    public DaoUserDetailsService daoUserDetailsService(@NonNull OsaApiUserDao userDao) {
        return new DaoUserDetailsService(userDao);
    }

    @Bean
    @NonNull
    public AuthenticationManager osaServerAuthenticationManager(@NonNull UserDetailsService userDetailsService,
                                                                @NonNull PasswordEncoder passwordEncoder) {
        var am = new DaoAuthenticationProvider(userDetailsService);
        am.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(am);
    }

    @Bean
    @NonNull
    // Unconditional like the chain above: in a merged context this is the filter that survives
    // and the chain adds it directly. The interface it implements is what the OC and OSC
    // security configurations look for before registering their own.
    public OsaServerJwtFilter osaServerJwtFilter(@NonNull OsaServerPropertyComponent osaServerPropertyComponent,
                                                 @NonNull UserDetailsService userDetailsService) {
        return new OsaServerJwtFilter(osaServerPropertyComponent, userDetailsService);
    }

}
