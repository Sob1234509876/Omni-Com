package io.github.sob1234509876.osa.server;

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
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

// The security assembly without the server's infrastructure: every test runs exactly the
// registration phase of a boot (Spring's configuration-class parsing over the real Main,
// auto-configurations and registration-time conditions included) and creates no bean, so no
// Mongo, FTP server or port is needed. OSA is the half of the family's merge contract that never
// backs off: its filter and chain register unconditionally, standalone or read behind another
// server's pair alike, which is why a merged context has to read OSA first (see the chain's
// comment in OsaServerSecurityConfiguration).
class OsaServerSecurityAssemblyTest {

    @Test
    @DisplayName("standalone Main registers OSA's JWT filter and chain, and nothing else of either type")
    void standaloneMainRegistersItsOwnFilterAndChain() {
        var registry = parse(Main.class);

        assertEquals(List.of("osaServerJwtFilter"), jwtFilters(registry));
        assertEquals(List.of("osaServerSecurityFilterChain"), chains(registry));
    }

    @Test
    @DisplayName("OSA never backs off: read behind another server's pair it still registers its own")
    void neverBacksOffBehindAnEarlierServersPair() {
        var registry = parse(EarlierServersSecurity.class, Main.class);

        assertEquals(Set.of("earlierServerJwtTokenFilter", "osaServerJwtFilter"), Set.copyOf(jwtFilters(registry)));
        assertEquals(Set.of("earlierServerSecurityFilterChain", "osaServerSecurityFilterChain"), Set.copyOf(chains(registry)));
    }

    // Stands in for whichever server's pair a merged context read before OSA. The bodies never
    // run: no bean is created by these tests.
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
