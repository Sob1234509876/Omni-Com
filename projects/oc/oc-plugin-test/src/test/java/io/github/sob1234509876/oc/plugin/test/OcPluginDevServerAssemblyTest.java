package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.server.annotation.EnableOcServer;
import io.github.sob1234509876.oc.server.configuration.OcServerMongoConfiguration;
import io.github.sob1234509876.oc.server.configuration.OcServerWebSocketConfiguration;
import io.github.sob1234509876.osa.api.OsaApiJwtTokenFilter;
import io.github.sob1234509876.osa.server.annotation.EnableOsaServer;
import io.github.sob1234509876.osa.server.configuration.OsaServerConfiguration;
import io.github.sob1234509876.osc.server.annotation.EnableOscServer;
import io.github.sob1234509876.osc.server.configuration.OscServerWebSocketConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.beans.factory.annotation.AnnotatedGenericBeanDefinition;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.context.annotation.ConfigurationClassPostProcessor;
import org.springframework.context.annotation.Import;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The merged launch's assembly without its infrastructure: every test here runs exactly the
// first phase of a boot — Spring's configuration-class parsing, auto-configurations and
// registration-time conditions (@ConditionalOnMissingBean included) — and stops before any bean
// is created, so the security merge is pinned in CI with no MongoDB, FTP server or port. The real
// boot is OcPluginDevServerTest.
class OcPluginDevServerAssemblyTest {

    @Test
    @DisplayName("merged launch: exactly one JWT filter and one chain, and both are OSA's")
    void mergedLaunchKeepsExactlyOsasFilterAndChain() {
        var registry = parse(OcPluginDevServer.class);

        assertEquals(List.of("osaServerJwtFilter"), jwtFilters(registry));
        assertEquals(List.of("osaServerSecurityFilterChain"), chains(registry));

        // The faces of all three servers share the one context.
        for (var bean : List.of("osaServerLoginController", "osaServerWellKnownService", "daoUserDetailsService",
                "osaServerAuthenticationManager",
                "oscServerReadController", "oscServerCreateController", "oscServerEventBusService",
                "oscServerUserHandshakeInterceptor",
                "ocServerReadController", "ocServerCommandController", "ocServerEventBusService",
                "ocServerUserHandshakeInterceptor"))
            assertTrue(registry.containsBeanDefinition(bean), bean);

        // Both event buses are registered through their own WebSocketConfigurer (imported
        // configuration classes sit under their fully-qualified name); neither replaces the
        // other.
        var webSocketConfigurers = List.of(registry.getBeanNamesForType(WebSocketConfigurer.class, true, false));
        assertTrue(webSocketConfigurers.contains(OcServerWebSocketConfiguration.class.getName()), webSocketConfigurers.toString());
        assertTrue(webSocketConfigurers.contains(OscServerWebSocketConfiguration.class.getName()), webSocketConfigurers.toString());

        // OC is read last, so its mongoTemplate (db oc) is the definition that survives the
        // same-name override: the merged database stays the one the launcher's yml names.
        assertEquals(OcServerMongoConfiguration.class.getName(), declaringClass(registry, "mongoTemplate"));

        // The merged mapper is the launcher's Boot-built definition, not OC's bare one: the
        // launcher is read after every import, and OSC's Instant fields depend on it.
        assertEquals(OcPluginDevServer.class.getName(), declaringClass(registry, "objectMapper"));
    }

    @Test
    @DisplayName("OSA read last: the back-off no longer sees it and two chains register")
    void readingOsaLastRegistersTwoChains() {
        var registry = parse(OsaReadLast.class);

        assertEquals(Set.of("ocServerJwtFilter", "osaServerJwtFilter"), Set.copyOf(jwtFilters(registry)));
        assertEquals(Set.of("ocServerSecurityFilterChain", "osaServerSecurityFilterChain"), Set.copyOf(chains(registry)));
    }

    @Test
    @DisplayName("OSA through an explicit @Import list on the annotated class: read last again, two chains")
    void explicitImportListIsReadAfterTheAnnotationImports() {
        var registry = parse(EnableOscPlusExplicitOsaImport.class);

        assertEquals(Set.of("oscServerJwtFilter", "osaServerJwtFilter"), Set.copyOf(jwtFilters(registry)));
        assertEquals(Set.of("oscServerSecurityFilterChain", "osaServerSecurityFilterChain"), Set.copyOf(chains(registry)));
    }

    // The launcher's shape with OSA moved to the end: exactly what must not happen.
    @EnableOcServer
    @EnableOscServer
    @EnableOsaServer
    static class OsaReadLast {
    }

    // The launcher's shape with OSA in an explicit @Import list instead of an annotation.
    @EnableOscServer
    @Import(OsaServerConfiguration.class)
    static class EnableOscPlusExplicitOsaImport {
    }

    private static List<String> jwtFilters(DefaultListableBeanFactory registry) {
        return List.of(registry.getBeanNamesForType(OsaApiJwtTokenFilter.class, true, false));
    }

    private static List<String> chains(DefaultListableBeanFactory registry) {
        return List.of(registry.getBeanNamesForType(SecurityFilterChain.class, true, false));
    }

    private static String declaringClass(DefaultListableBeanFactory registry, String beanName) {
        return ((AnnotatedBeanDefinition) registry.getBeanDefinition(beanName)).getFactoryMethodMetadata()
                .getDeclaringClassName();
    }

    // The registration phase of a boot and nothing else: the sources become bean definitions in
    // the given order and Spring's real configuration-class post-processor parses them (imports,
    // auto-configurations and registration-time conditions included). No bean is created.
    private static DefaultListableBeanFactory parse(Class<?>... sources) {
        var registry = new DefaultListableBeanFactory();

        for (var source : sources)
            registry.registerBeanDefinition(source.getName(), new AnnotatedGenericBeanDefinition(source));

        new ConfigurationClassPostProcessor().postProcessBeanDefinitionRegistry(registry);
        return registry;
    }

}
