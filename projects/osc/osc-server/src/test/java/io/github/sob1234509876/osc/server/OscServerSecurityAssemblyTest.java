package io.github.sob1234509876.osc.server;

import io.github.sob1234509876.osa.api.OsaApiJwtTokenFilter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.AnnotatedGenericBeanDefinition;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.ConfigurationClassPostProcessor;
import org.springframework.security.web.SecurityFilterChain;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The security assembly without the server's infrastructure: every test runs exactly the
// registration phase of a boot (Spring's configuration-class parsing over the real Main,
// auto-configurations and registration-time conditions included) and creates no bean, so no
// Mongo, FTP server or port is needed. Pins that @ConditionalOnMissingBean leaves the standalone
// server untouched, and that it does back off once another server's pair was read first - the
// contract the single-process launch (oc-plugin-test's OcPluginDevServer) relies on.
class OscServerSecurityAssemblyTest {

    @Test
    @DisplayName("standalone Main registers OSC's JWT filter and chain, and nothing else of either type")
    void standaloneMainRegistersItsOwnFilterAndChain() {
        var registry = parse(Main.class);

        assertEquals(List.of("oscServerJwtFilter"), jwtFilters(registry));
        assertEquals(List.of("oscServerSecurityFilterChain"), chains(registry));
    }

    @Test
    @DisplayName("behind an already registered JWT filter and chain, OSC registers neither of its own")
    void backsOffBehindAnEarlierServersPair() {
        var registry = parse(EarlierServersSecurity.class, Main.class);

        assertEquals(List.of("earlierServerJwtTokenFilter"), jwtFilters(registry));
        assertEquals(List.of("earlierServerSecurityFilterChain"), chains(registry));
        assertFalse(registry.containsBeanDefinition("oscServerJwtFilter"));
        assertFalse(registry.containsBeanDefinition("oscServerSecurityFilterChain"));

        // The back-off is confined to the pair: the rest of the server registers as before
        // (the JWKS service included; nothing verifies through it in that context, and its
        // startup pull is best-effort).
        assertTrue(registry.containsBeanDefinition("oscServerReadController"));
        assertTrue(registry.containsBeanDefinition("oscServerOsaJwksService"));
    }

    // Stands in for whichever server's pair a merged context read before OSC (OSA's in the
    // single-process launch). The bodies never run: no bean is created by these tests.
    @Configuration
    static class EarlierServersSecurity {

        @Bean
        OsaApiJwtTokenFilter earlierServerJwtTokenFilter() {
            throw new UnsupportedOperationException("registration-phase test: never instantiated");
        }

        @Bean
        SecurityFilterChain earlierServerSecurityFilterChain() {
            throw new UnsupportedOperationException("registration-phase test: never instantiated");
        }

    }

    private static List<String> jwtFilters(DefaultListableBeanFactory registry) {
        return List.of(registry.getBeanNamesForType(OsaApiJwtTokenFilter.class, true, false));
    }

    private static List<String> chains(DefaultListableBeanFactory registry) {
        return List.of(registry.getBeanNamesForType(SecurityFilterChain.class, true, false));
    }

    // The registration phase of a boot and nothing else: the sources become bean definitions in
    // the given order and Spring's real configuration-class post-processor parses them. No bean
    // is created.
    private static DefaultListableBeanFactory parse(Class<?>... sources) {
        var registry = new DefaultListableBeanFactory();

        for (var source : sources)
            registry.registerBeanDefinition(source.getName(), new AnnotatedGenericBeanDefinition(source));

        new ConfigurationClassPostProcessor().postProcessBeanDefinitionRegistry(registry);
        return registry;
    }

}
