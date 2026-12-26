package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayer;
import io.github.sob1234509876.oc.server.service.OcServerReadService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The read endpoints the client bootstraps and probes with: the world bootstrap payload
// (identity fields plus the dimension list), the ping latency probe and the private player
// entity snapshot behind the jump-to-player camera button. One endpoint per @Test.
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
    @DisplayName("ping：tps 是最近一秒内实测完成的 tick 数（没 tick 过为 0）")
    void pingCarriesTheMeasuredTps() {
        var fixture = OcServerTestSupport.fixture();
        var readService = new OcServerReadService(fixture.engineService);

        assertEquals(0d, fixture.engineService.getTps(), 0d, "no tick has run yet");

        int ran = 7;
        for (int i = 0; i < ran; i++) {
            fixture.engineService.tickOnce();
        }

        Object tps = readService.ping().getBody().get("tps");
        assertTrue(tps instanceof Double, "the figure travels as a double, got " + tps);
        // The ticks above all ran inside the window: the count is exactly how many ran, unless the
        // machine was slow enough to push the first ones past the window edge.
        assertTrue((Double) tps >= 1d && (Double) tps <= ran,
                "measured " + tps + " ticks over the last second after " + ran + " ticks");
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

    @Test
    @DisplayName("player/entity：生成后 200，回 entityId、维度名与实例的实时坐标")
    void playerEntityAnswersWithTheLiveCoordinates() {
        var fixture = OcServerTestSupport.bareFixture();
        var readService = new OcServerReadService(fixture.engineService);

        var record = new OcServerApiPlayer();
        record.setId(OcServerTestSupport.PLAYER);
        fixture.engineService.stageOpeningBase(record);
        fixture.engine.tick();

        // The persisted entityId is not written by the spawn task itself (no Mongo on the
        // engine thread), so this exercises the in-memory owner map fallback too.
        ResponseEntity<io.github.sob1234509876.oc.server.api.player.OcServerApiPlayerEntity> response =
                readService.getPlayerEntity(record);

        assertEquals(200, response.getStatusCode().value());
        var body = response.getBody();
        assertNotNull(body);
        long claimedId = fixture.engineService.getEntityOwners().keySet().iterator().next();
        assertEquals(claimedId, body.getEntityId(), "the entity id matches the claim");
        assertEquals("surface", body.getDimension(), "the base spawns on the surface");
        var entity = findPlayerInstance(fixture);
        assertEquals(entity.getLocation().getX(), body.getX(), "x is the live precise location");
        assertEquals(entity.getLocation().getY(), body.getY(), "y is the live precise location");
    }

    @Test
    @DisplayName("player/entity：没有玩家实体时 404，description 头为 Player entity not found")
    void playerEntityAnswers404WithoutAnEntity() {
        var fixture = OcServerTestSupport.bareFixture();
        var readService = new OcServerReadService(fixture.engineService);

        var record = new OcServerApiPlayer();
        record.setId(OcServerTestSupport.PLAYER);
        record.setBaseSpawned(true);
        record.setEntityId(7L);

        ResponseEntity<io.github.sob1234509876.oc.server.api.player.OcServerApiPlayerEntity> response =
                readService.getPlayerEntity(record);

        assertEquals(404, response.getStatusCode().value());
        assertEquals("Player entity not found", response.getHeaders().getFirst("description"),
                "the shared error contract travels in the description header");
    }

    private io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance findPlayerInstance(
            OcServerTestSupport.Fixture fixture) {
        for (var dimension : fixture.engine.dimensions()) {
            for (var raw : dimension.getLoadedChunks()) {
                if (!(raw instanceof io.github.sob1234509876.oc.engine.OcEngineChunk chunk)) {
                    continue;
                }
                for (var entity : io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess
                        .entitiesIn(chunk)) {
                    if (entity.getType().getNameKey().equals(OcEngine.PLAYER_ENTITY_KEY)) {
                        return entity;
                    }
                }
            }
        }
        throw new AssertionError("no player entity spawned");
    }

}
