package io.github.sob1234509876.oc.server.configuration;

import io.github.sob1234509876.oc.server.security.filter.OcServerJwtFilter;
import io.github.sob1234509876.oc.server.service.OcServerOsaJwksService;
import io.github.sob1234509876.osa.api.OsaApiJwtTokenFilter;
import jakarta.servlet.Filter;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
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

@Data
@NoArgsConstructor
@Configuration
@Import(OcServerServiceConfiguration.class)
public class OcServerSecurityConfiguration {

    @Bean
    @NonNull
    // Registers only while no SecurityFilterChain is registered yet: OSA's chain has the same
    // /public, /private, /anonymous rules and covers the OC paths, so in a context hosting both
    // (oc-plugin-test's single-process dev launch) one catch-all chain serves everything. The
    // condition only sees what was registered before this configuration was processed, which
    // makes the import order part of the contract: OSA's security configuration has to come
    // first. Read first by mistake, OC registers its pair and OSA (unconditional) adds its own,
    // and that merge never starts: the marker-typed filter parameter below finds two candidates,
    // and Spring Security 6 refuses a second catch-all chain anyway
    // (UnreachableFilterChainException). Standalone OC has nothing before it and registers as
    // before.
    @ConditionalOnMissingBean(SecurityFilterChain.class)
    public SecurityFilterChain ocServerSecurityFilterChain(@NonNull HttpSecurity httpSecurity, @NonNull OsaApiJwtTokenFilter jwtTokenFilter) throws Exception {
        httpSecurity.authorizeHttpRequests(authorizationManagerRequestMatcherRegistry -> authorizationManagerRequestMatcherRegistry.requestMatchers(HttpMethod.OPTIONS, "/**")
                        .permitAll()
                        .requestMatchers("/private/**")
                        .authenticated()
                        .requestMatchers("/public/**")
                        .permitAll()
                        // The JWKS path: standalone OC serves nothing behind it (the rule is
                        // inert). It matters to a deployment that hosts OSA's
                        // /.well-known/jwks.json in this same process while this chain is the
                        // surviving one: the path this server's own JwtFilter pulls its keys
                        // from has to stay open.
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
                // Typed as the shared marker instead of OcServerJwtFilter: whichever JWT filter
                // the context ended up with is the one this chain runs. The marker is not a
                // servlet type on purpose (the api module carries no servlet dependency), hence
                // the cast; every implementation is a OncePerRequestFilter.
                .addFilterBefore((Filter) jwtTokenFilter, UsernamePasswordAuthenticationFilter.class);

        return httpSecurity.build();
    }

    @Bean
    @NonNull
    // Same back-off as the chain, keyed on the shared marker so that the filters of OSA, OC and
    // OSC count as one responsibility: registers only while no OsaApiJwtTokenFilter is
    // registered yet, with the same import order contract (OSA's security configuration first).
    // Every server of the family registers its filter and chain as one pair, so in practice the
    // chain above backs off with this bean; a context holding only a foreign filter would still
    // get the chain, running that filter through the marker-typed parameter.
    @ConditionalOnMissingBean(OsaApiJwtTokenFilter.class)
    public OcServerJwtFilter ocServerJwtFilter(@NonNull OcServerOsaJwksService ocServerOsaJwksService) {
        return new OcServerJwtFilter(ocServerOsaJwksService);
    }

}
