package io.github.sob1234509876.oc.server.configuration;

import io.github.sob1234509876.oc.server.api.player.OcApiPlayerDao;
import io.github.sob1234509876.oc.server.security.filter.OcServerJwtFilter;
import io.github.sob1234509876.oc.server.service.OcServerOsaJwksService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Slf4j
@Data
@NoArgsConstructor
@Configuration
@Import(OcServerServiceConfiguration.class)
public class OcServerSecurityConfiguration {

    @Bean
    @NonNull
    public SecurityFilterChain ocServerSecurityFilterChain(@NonNull HttpSecurity httpSecurity, @NonNull OcServerJwtFilter ocServerJwtFilter) throws Exception {
        httpSecurity.authorizeHttpRequests(authorizationManagerRequestMatcherRegistry -> authorizationManagerRequestMatcherRegistry.requestMatchers(HttpMethod.OPTIONS, "/**")
                        .permitAll()
                        .requestMatchers("/private/**")
                        .authenticated()
                        .requestMatchers("/public/**")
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
                    cfg.setExposedHeaders(List.of("description"));

                    var src = new UrlBasedCorsConfigurationSource();
                    src.registerCorsConfiguration("/**", cfg);

                    httpSecurityCorsConfigurer.configurationSource(src);
                })
                .addFilterBefore(ocServerJwtFilter, UsernamePasswordAuthenticationFilter.class);

        return httpSecurity.build();
    }

    @Bean
    @NonNull
    public OcServerJwtFilter ocServerJwtFilter(@NonNull OcServerOsaJwksService ocServerOsaJwksService,
                                               @NonNull OcApiPlayerDao playerDao) {
        return new OcServerJwtFilter(ocServerOsaJwksService, playerDao);
    }

}
