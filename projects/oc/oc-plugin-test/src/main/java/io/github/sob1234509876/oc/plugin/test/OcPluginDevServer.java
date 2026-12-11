package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.server.configuration.OcServerConfiguration;
import io.github.sob1234509876.osa.api.OsaApiUserDao;
import io.github.sob1234509876.osa.server.configuration.OsaServerControllerConfiguration;
import io.github.sob1234509876.osa.server.configuration.OsaServerSecurityMiscellaneousConfiguration;
import io.github.sob1234509876.osa.server.security.DaoUserDetailsService;
import lombok.NonNull;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.data.mongo.MongoRepositoriesAutoConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

// The single-process development launcher: 'gradlew :projects:oc:oc-plugin-test:run' boots
// the OSA server and the OC game server sharing ONE ApplicationContext (one JVM, one port,
// this module's application.yml), then registers this module's content plugin into the live
// engine — the tight "change plugin content, restart, play" loop.
//
// Assembly contract:
// - One application.yml ships in this module's resources (port 8080, mongo db oc). It sits in
//   front of the servers' own ymls on the run task classpath, so the merged process listens
//   on 8080 and both servers' collections merge into a single dev database.
// - Security: the merged context keeps exactly ONE catch-all SecurityFilterChain — the OC
//   one, which verifies OSA-signed tokens through the JWKS endpoint and exposes the
//   description CORS header the client reads. Spring Security 6 refuses a second catch-all
//   chain outright (UnreachableFilterChainException), so the OSA chain is not imported at
//   all; the OSA wiring enters through its controller/service configuration (which carries
//   the mongo and ftp beans) plus the miscellaneous security configuration (the password
//   encoder), and the launcher itself provides the one service-side bean OSA normally gets
//   from its security configuration: the DaoUserDetailsService the login service authenticates
//   against. OSA's own chain, JwtFilter and AuthenticationManager stay out — the OC JwtFilter
//   covers token verification for both faces in this process.
// - Known rough edges, accepted for development: the two servers' same-named infrastructure
//   beans (mongoTemplate) coexist by overriding and the last import wins (set below); OSA's
//   /admin/** has no chain rule in the merged context (the OC chain denies what it does not
//   know) and the /private/osa/whoami subject shape is OSA-user vs OC-player mismatched. The
//   JWKS path itself works — the OC chain permits /.well-known/** for exactly this launch.
// - The plugin does NOT ride the production path (jar manifest attribute plus URLClassLoader
//   via the oc-server plugins-folder scanner): on the run task classpath the plugin class is
//   directly constructible, so a plain new is the same seam without the child loader. Dev and
//   prod therefore differ in classloading only — the instance lands in the same Spring
//   singleton registry and the same engine registries either way.
@EnableAutoConfiguration(exclude = MongoRepositoriesAutoConfiguration.class)
@Import({OsaServerControllerConfiguration.class,
        OsaServerSecurityMiscellaneousConfiguration.class,
        OcServerConfiguration.class})
public class OcPluginDevServer {

    // The one OSA bean the login path needs that normally lives inside
    // OsaServerSecurityConfiguration (its chain stays out of this merged context, see the
    // class comment). Mirror of the OSA bean method; watch OSA for signature drift.
    @Bean
    @NonNull
    public DaoUserDetailsService daoUserDetailsService(@NonNull OsaApiUserDao userDao) {
        return new DaoUserDetailsService(userDao);
    }

    public static void main(String[] args) {
        start(args);
    }

    // The boot + register entry the launcher test reuses (kept as one seam so the test boots
    // exactly what main boots).
    @NonNull
    public static ConfigurableApplicationContext start(String... args) {
        var application = new SpringApplication(OcPluginDevServer.class);
        // Both servers define a same-named mongoTemplate (and generally same-named basic
        // infrastructure beans); last-import-wins is the merge semantic this launcher relies
        // on, so the local context must tolerate the redefinition. The same-named collections
        // do not collide, which is what keeps the merged template functionally correct.
        application.setAllowBeanDefinitionOverriding(true);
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
