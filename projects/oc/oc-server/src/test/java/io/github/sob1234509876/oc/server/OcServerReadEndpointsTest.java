package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.server.service.OcServerReadService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The public read endpoints the client bootstraps and probes with: the world bootstrap payload
// (identity fields plus the dimension list) and the ping latency probe. One endpoint per @Test.
class OcServerReadEndpointsTest {

    @Test
    @DisplayName("bootstrap：携带 engineName 与 mapName，维度表以序号为 id")
    void bootstrapCarriesEngineAndMapIdentity() {
        var fixture = OcServerTestSupport.fixture();
        var readService = new OcServerReadService(fixture.engineService);

        var body = readService.bootstrap().getBody();

        assertNotNull(body);
        assertEquals("engine", body.get("engineName"), "the engine instance's own name");
        assertEquals("overworld", body.get("mapName"), "the first map a new player lands on");
        assertTrue(body.containsKey("world"), "the world document rides along");
        assertEquals(1, ((java.util.List<?>) body.get("dimensions")).size(),
                "the fresh engine carries only the surface dimension");
    }

    @Test
    @DisplayName("ping：serverTime 是当前墙钟附近的 epoch 毫秒")
    void pingCarriesTheServerWallClock() {
        var fixture = OcServerTestSupport.fixture();
        var readService = new OcServerReadService(fixture.engineService);

        long before = System.currentTimeMillis();
        var body = readService.ping().getBody();
        long after = System.currentTimeMillis();

        assertNotNull(body);
        Object stamp = body.get("serverTime");
        assertTrue(stamp instanceof Long, "the stamp travels as an epoch milli long");
        long serverTime = (Long) stamp;
        assertTrue(serverTime >= before && serverTime <= after,
                "serverTime " + serverTime + " falls in the call window [" + before + ", " + after
                        + "]");
    }
}
