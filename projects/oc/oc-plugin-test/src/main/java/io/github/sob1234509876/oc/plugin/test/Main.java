package io.github.sob1234509876.oc.plugin.test;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.server.annotation.EnableOcServer;
import io.github.sob1234509876.osa.server.annotation.EnableOsaServer;
import io.github.sob1234509876.osc.server.annotation.EnableOscServer;
import lombok.NonNull;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.data.mongo.MongoRepositoriesAutoConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

// The single-process development launcher: 'gradlew :projects:oc:oc-plugin-test:run' boots
// the OSA server, the OSC chat server and the OC game server sharing ONE ApplicationContext (one
// JVM, one port, this module's application.yml), then registers this module's content plugin into
// the live engine — the tight "change plugin content, restart, play" loop.
//
// Assembly contract:
// - One application.yml ships in this module's resources (port 8080, mongo db oc). It sits in
//   front of the servers' own ymls on the run task classpath, so the merged process listens
//   on 8080 and the three servers' collections merge into a single dev database.
// - The three @Enable annotations are the whole import list, and their declaration order is part
//   of the contract. Spring reads the @Import of every annotation on a class before the class's
//   own @Import, in declaration order — which is why there is no explicit @Import list here: on
//   this class it would be read AFTER all three annotations and could not put OSA first. OSA is
//   first for the security reason below; OC is last so its mongoTemplate (db oc) is the one that
//   survives the same-name override.
// - Security: the merged context keeps exactly ONE catch-all SecurityFilterChain and ONE JWT
//   filter — OSA's. OSA's pair registers unconditionally, while the OC and OSC pairs back off
//   through @ConditionalOnMissingBean as soon as another one is registered already; that check
//   only sees what was registered before it, hence OSA first. A mis-ordered merge never starts,
//   so it can not silently serve the wrong chain: two JWT filters leave the first-read chain's
//   filter parameter ambiguous, and Spring Security 6 refuses a second catch-all chain outright
//   anyway (UnreachableFilterChainException); MainAssemblyTest pins the order.
//   OSA's chain covers the OC and OSC paths with the same /public and /private rules, and
//   OSA's filter serves the whole merged surface: it verifies with the local signing key (no JWKS
//   self-call inside this process), reads the token from the header or ?token=, and authenticates
//   the lightweight OsaApiUser the OC/OSC controllers, handshake interceptors and lazy-create
//   services expect. OSA's security configuration brings the DaoUserDetailsService and the
//   AuthenticationManager along, so the security merge needs no launcher-side bean.
// - The merged ObjectMapper is the one bean this launcher declares. Same lesson as the security
//   merge — a server's own definition must not simply be the one that survives. OC declares a
//   bare new ObjectMapper() (its DTOs need no module), and that single bean backs Boot's Jackson
//   auto-configuration off for the whole context; OSC's DTOs carry java.time.Instant fields,
//   which a bare mapper cannot serialize, so every OSC message push and every room, message or
//   request response answered 500 before this override. The definition below is named like OC's,
//   so it wins the same-name override (the launcher is read after every import), and it builds
//   exactly what Boot would have built: the auto-configured builder carries the JavaTimeModule
//   and the spring.jackson.* properties. Standalone servers never see it.
// - Known rough edges, accepted for development: the three servers' same-named infrastructure
//   beans (mongoTemplate) coexist by overriding and the last import wins (set below), and the OC
//   and OSC JWKS services are still created although nothing verifies through them here — their
//   startup pull is best-effort, so it only logs.
// - Logging: logback-spring.xml in this module mirrors every log line into logs/<start time>.log
//   (one file per launch, see stampLogFile), so a failed boot leaves its stack traces on disk.
// - The plugin does NOT ride the production path (jar manifest attribute plus URLClassLoader
//   via the oc-server plugins-folder scanner): on the run task classpath the plugin class is
//   directly constructible, so a plain new is the same seam without the child loader. Dev and
//   prod therefore differ in classloading only — the instance lands in the same Spring
//   singleton registry and the same engine registries either way.
@EnableAutoConfiguration(exclude = MongoRepositoriesAutoConfiguration.class)
@EnableOsaServer
@EnableOscServer
@EnableOcServer
public class Main {

    // The merged ObjectMapper, see the class comment. Mirror of Boot's own jacksonObjectMapper
    // bean method (JacksonAutoConfiguration): the builder is Boot's auto-configured prototype
    // bean, so the result is the mapper every standalone server except OC already runs on.
    // Watch OC's objectMapper bean method for drift: as long as it stays a bare mapper, OSC's
    // Instant fields need this override.
    @Bean
    @NonNull
    public ObjectMapper objectMapper(@NonNull Jackson2ObjectMapperBuilder builder) {
        return builder.build();
    }

    public static void main(String[] args) {
        start(args);
    }

    // One log file per launch, logs/<start time>.log: the timestamp is stamped before the context
    // boots because logback-spring.xml names the file from it. Repeated launches inside one
    // second (the launcher tests) get a sequence suffix rather than overwriting each other.
    // The system property is only set when absent, so -Doc.log.file=... on the command line wins.
    private static final java.time.format.DateTimeFormatter LOG_TIME =
            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private static void stampLogFile() {
        if (System.getProperty("oc.log.file") != null) {
            return;
        }
        var now = java.time.LocalDateTime.now();
        var name = now.format(LOG_TIME);
        var directory = new java.io.File(System.getProperty("oc.log.dir", "logs")).getAbsoluteFile();
        for (int suffix = 1; new java.io.File(directory, name + ".log").exists(); suffix++) {
            name = now.format(LOG_TIME) + "-" + suffix;
        }
        System.setProperty("oc.log.file", name);
    }

    // The boot + register entry the launcher tests reuse (kept as one seam so the tests boot
    // exactly what main boots).
    @NonNull
    public static ConfigurableApplicationContext start(String... args) {
        var application = new SpringApplication(Main.class);
        // The three servers define a same-named mongoTemplate (and generally same-named basic
        // infrastructure beans); last-import-wins is the merge semantic this launcher relies
        // on, so the local context must tolerate the redefinition. The same-named collections
        // do not collide, which is what keeps the merged template functionally correct.
        application.setAllowBeanDefinitionOverriding(true);
        stampLogFile();
        ConfigurableApplicationContext context = application.run(args);
        registerPlugin(context);
        return context;
    }

    // Registration timing: this runs after the refresh finished, so onRegister writes into
    // the live engine registries and the system consumes the content from the next tick on.
    // The instruction restore in the engine service already ran during boot — restored
    // instructions that reference plugin content may have been skipped by that startup
    // order; the command re-registration path covers them again, matching the restart
    // semantics.
    private static void registerPlugin(@NonNull ConfigurableApplicationContext context) {
        var plugin = new OcTestContentPlugin();
        context.getBeanFactory().registerSingleton(plugin.getName(), plugin);
        plugin.onRegister(context.getBean(OcEngine.class));
    }

}
