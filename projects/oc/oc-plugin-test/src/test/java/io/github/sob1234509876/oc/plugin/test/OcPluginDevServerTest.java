package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The real single-process launch needs the same live infrastructure the standalone servers
// need (a MongoDB on localhost:27017 for the world document restore and an FTP server on
// localhost:21 that the FtpTemplate connects to at boot), so it is disabled: CI must not
// depend on external services — start Mongo and FTP locally and run this test by hand to
// verify the launcher end to end.
@Disabled("needs a local MongoDB (27017) and FTP server (21); run by hand with both up")
class OcPluginDevServerTest {

    @Test
    @DisplayName("单进程真启动：上下文就绪、引擎在场、插件注册为单例并登记内容")
    void bootsOneProcessWithBothServersAndRegistersThePlugin() {
        try (ConfigurableApplicationContext context = OcPluginDevServer.start()) {
            var engine = context.getBean(OcEngine.class);

            // The plugin registered after the refresh: its instance is a singleton and its
            // content landed in the live engine registries.
            assertNotNull(context.getBean("test-content"));
            assertTrue(engine.registryOf(OcEngineApiEntity.class).containsKey("player"));

            // Both servers' faces are up in the one context: the JWKS service (OC side) and
            // the OSA user dao both resolve from the shared registry.
            assertNotNull(context.getBean("ocServerOsaJwksService"));
            assertNotNull(context.getBean("userDao"));
        }
    }

}
