package io.github.sob1234509876.oc.server.configuration;

import io.github.sob1234509876.oc.server.api.player.OcApiPlayerDao;
import io.github.sob1234509876.oc.server.security.filter.OcServerJwtFilter;
import io.github.sob1234509876.oc.server.service.OcServerOsaJwksService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Data
@NoArgsConstructor
@Configuration
@Import(OcServerServiceConfiguration.class)
public class OcServerSecurityConfiguration {

    @Bean
    @NonNull
    // Order 1: in the single-process dev launch (oc-plugin-test's OcPluginDevServer hosts OSA
    // and OC in one context) the injected SecurityFilterChain list sorts by @Order and the
    // first chain serves every request — the OC chain wins that merge on purpose: it verifies
    // OSA-signed tokens through the JWKS endpoint and exposes the description CORS header the
    // client reads. A standalone OC server has exactly one chain, so the value is inert there.
    @Order(1)
    public SecurityFilterChain ocServerSecurityFilterChain(@NonNull HttpSecurity httpSecurity, @NonNull OcServerJwtFilter ocServerJwtFilter) throws Exception {
        httpSecurity.authorizeHttpRequests(authorizationManagerRequestMatcherRegistry -> authorizationManagerRequestMatcherRegistry.requestMatchers(HttpMethod.OPTIONS, "/**")
                        .permitAll()
                        .requestMatchers("/private/**")
                        .authenticated()
                        .requestMatchers("/public/**")
                        .permitAll()
                        // The JWKS path: standalone OC serves nothing behind it (the rule is
                        // inert), but the single-process dev launch (oc-plugin-test's
                        // OcPluginDevServer) serves OSA's /.well-known/jwks.json in this same
                        // process — the path this server's own JwtFilter pulls its keys from.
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
