package io.github.sob1234509876.oc.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBulletInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiBullet;
import io.github.sob1234509876.oc.server.security.OcServerUserHandshakeInterceptor;
import io.github.sob1234509876.oc.server.service.OcServerContentService;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// The bullet exposure surface: the sliding bullets frame (full live set per dimension, once per
// tick while anything flies, one empty frame clearing the last rows) and the bullet registry /
// texture kinds the client resolves projectile sprites through. Bullets stay out of
// entity-changed and the subscription snapshot (OcServerDirtyTrackerTest pins the first half).
class OcServerBulletExposureTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String BULLET_KEY = "oc.testplugin.bullet.test-shell";

    // Runs every pushed send on the calling thread so the frame assertions stay deterministic.
    private static ExecutorService directExecutor() {
        return new AbstractExecutorService() {

            @Override
            public void execute(Runnable command) {
                command.run();
            }

            @Override
            public void shutdown() {
            }

            @Override
            public List<Runnable> shutdownNow() {
                return List.of();
            }

            @Override
            public boolean isShutdown() {
                return false;
            }

            @Override
            public boolean isTerminated() {
                return false;
            }

            @Override
            public boolean awaitTermination(long timeout, TimeUnit unit) {
                return true;
            }
        };
    }

    // A session whose handshake principal is the fixture player and whose sends land in `sent`.
    private static WebSocketSession capturingSession(String id, List<String> sent) throws Exception {
        var session = mock(WebSocketSession.class);

        when(session.getAttributes()).thenReturn(Map.of(
                OcServerUserHandshakeInterceptor.OC_USER_ATTRIBUTE, OcServerTestSupport.PLAYER));
        when(session.isOpen()).thenReturn(true);
        when(session.getId()).thenReturn(id);
        doAnswer(invocation -> {
            sent.add(((TextMessage) invocation.getArgument(0)).getPayload());
            return null;
        }).when(session).sendMessage(any(TextMessage.class));

        return session;
    }

    private static void subscribe(OcServerTestSupport.Fixture fx, WebSocketSession session,
            long dimensionId) throws Exception {
        fx.eventBus.handleTextMessage(session, new TextMessage(
                "{\"event\":\"subscribe\",\"dimensionId\":" + dimensionId + "}"));
    }

    // The bullets frames among the raw JSON payloads a session received, parsed as maps in order.
    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> bulletsFrames(List<String> sent) throws Exception {
        var frames = new ArrayList<Map<String, Object>>();

        for (var payload : sent) {
            Map<String, Object> frame = MAPPER.readValue(payload, Map.class);

            if (OcServerEngineService.BULLETS_EVENT.equals(frame.get("event")))
                frames.add(frame);
        }

        return frames;
    }

    @Test
    @DisplayName("bullets 帧：每 tick 推该维度全部存活子弹（绝对位置/朝向/速度/阵营），全部死亡后补一帧空列表再停发")
    void bulletsFrameCarriesLiveBulletsAndClearsThemWhenGone() throws Exception {
        var fx = OcServerTestSupport.fixture();
        fx.eventBus.setSendExecutor(directExecutor());
        var sent = new ArrayList<String>();
        var session = capturingSession("s1", sent);
        fx.eventBus.afterConnectionEstablished(session);

        // The bullet type the row points at: a texture URL (for the registry kind) and speed 2
        // tiles/tick, so one tick moves the shell exactly 2 tiles along its rotation.
        var type = new OcEngineBullet(BULLET_KEY, "test shell", 0L);
        type.setSpeed(2d);
        fx.engine.registryOf(OcEngineApiBullet.class).put(type.getNameKey(), type);

        var chunk = fx.engine.dimensions().get(0).loadChunk(0, 0);
        var bullet = new OcEngineBulletInstance("i900001", type);
        bullet.setX(10.25);
        bullet.setY(20.5);
        bullet.setRotation(0d);
        OcEngineChunkAccess.addBullet(chunk, bullet);

        subscribe(fx, session, 0);
        sent.clear();

        fx.engineService.tickOnce();

        var frames = bulletsFrames(sent);
        assertEquals(1, frames.size(), "one bullets frame per tick for the dimension with bullets");
        var frame = frames.get(0);
        assertEquals(0, ((Number) frame.get("dimensionId")).intValue());
        assertTrue(frame.get("tick") instanceof Number, "the frame carries the engine tick");
        var rows = (List<Map<String, Object>>) frame.get(OcServerEngineService.BULLETS_FIELD);
        assertEquals(1, rows.size());
        var row = rows.get(0);
        assertEquals(900001L, ((Number) row.get(OcServerApiBullet.ID_FIELD)).longValue());
        assertEquals(BULLET_KEY, row.get(OcServerApiBullet.TYPE_NAME_FIELD));
        assertEquals(0, ((Number) row.get(OcServerApiBullet.DIMENSION_ID_FIELD)).intValue());
        // The shell flew one step of speed 2 along rotation 0 (+X) before the frame was built.
        assertEquals(12.25d, ((Number) row.get(OcServerApiBullet.X_FIELD)).doubleValue(), 1e-9);
        assertEquals(20.5d, ((Number) row.get(OcServerApiBullet.Y_FIELD)).doubleValue(), 1e-9);
        assertEquals(0d, ((Number) row.get(OcServerApiBullet.ROTATION_FIELD)).doubleValue(), 1e-9);
        assertEquals(2d, ((Number) row.get(OcServerApiBullet.SPEED_FIELD)).doubleValue(), 1e-9);
        assertEquals(bullet.getTeam().getNameKey(), row.get(OcServerApiBullet.TEAM_FIELD));
        assertTrue(fx.engineService.entitiesOfDimension(0).stream()
                        .noneMatch(entity -> entity.getId() == 900001L),
                "a bullet never leaks into the entity snapshot");

        // The last bullet dies: the next tick answers one empty frame (the client clears its rows)
        // and the empty frame is repeated for the whole clear window, so a clearing frame skipped
        // by a busy socket round is re-sent instead of leaving a ghost bullet on the client.
        OcEngineChunkAccess.removeBullet(chunk, bullet);
        sent.clear();
        fx.engineService.tickOnce();

        var clearing = bulletsFrames(sent);
        assertEquals(1, clearing.size(), "the death tick still sends the dimension one frame");
        assertEquals(0, ((Number) clearing.get(0).get("dimensionId")).intValue());
        assertTrue(((List<?>) clearing.get(0).get(OcServerEngineService.BULLETS_FIELD)).isEmpty(),
                "the clearing frame carries an empty list");

        sent.clear();
        for (int i = 0; i < OcServerEngineService.BULLET_CLEAR_FRAMES - 1; i++) {
            fx.engineService.tickOnce();
        }
        List<Map<String, Object>> repeated = bulletsFrames(sent);
        assertEquals(OcServerEngineService.BULLET_CLEAR_FRAMES - 1, repeated.size(),
                "the empty frame repeats for the rest of the clear window");
        for (var clearFrame : repeated) {
            assertEquals(0, ((Number) clearFrame.get("dimensionId")).intValue());
            assertTrue(((List<?>) clearFrame.get(OcServerEngineService.BULLETS_FIELD)).isEmpty(),
                    "every repeated frame is empty");
        }

        // Nothing left to clear: after the clear window no bullets frame is sent any more.
        sent.clear();
        fx.engineService.tickOnce();
        assertTrue(bulletsFrames(sent).isEmpty(),
                "an idle dimension sends no bullets frames once the clear window ends");
    }

    @Test
    @DisplayName("bullets 帧按维度路由：订阅别的维度的会话收不到")
    void bulletsFrameIsRoutedToTheDimensionsSubscribers() throws Exception {
        var fx = OcServerTestSupport.fixture();
        fx.eventBus.setSendExecutor(directExecutor());
        var zeroSent = new ArrayList<String>();
        var oneSent = new ArrayList<String>();
        var zeroSession = capturingSession("s0", zeroSent);
        var oneSession = capturingSession("s1", oneSent);
        fx.eventBus.afterConnectionEstablished(zeroSession);
        fx.eventBus.afterConnectionEstablished(oneSession);

        var type = new OcEngineBullet(BULLET_KEY, "test shell", 0L);
        var bullet = new OcEngineBulletInstance("i900002", type);
        bullet.setX(3d);
        bullet.setY(3d);
        OcEngineChunkAccess.addBullet(fx.engine.dimensions().get(0).loadChunk(0, 0), bullet);

        subscribe(fx, zeroSession, 0);
        subscribe(fx, oneSession, 1);
        zeroSent.clear();
        oneSent.clear();

        fx.engineService.tickOnce();

        assertEquals(1, bulletsFrames(zeroSent).size(), "the dimension-0 subscriber gets the frame");
        assertTrue(bulletsFrames(oneSent).isEmpty(), "the dimension-1 subscriber does not");
    }

    @Test
    @DisplayName("registry bullet 条目带 textureUrl（无贴图的类型不带）；texture kind=bullet 下发贴图字节")
    void bulletRegistryAndTextureKinds(@TempDir Path tempDir) throws Exception {
        var fx = OcServerTestSupport.fixture();
        var service = new OcServerContentService(fx.engine);
        Path svg = tempDir.resolve("test-shell.svg");
        Files.writeString(svg,
                "<svg xmlns='http://www.w3.org/2000/svg' width='12' height='28'/>",
                StandardCharsets.UTF_8);
        var textured = new OcEngineBullet(BULLET_KEY, "test shell", 0L);
        textured.setTexture(svg.toUri().toURL());
        fx.engine.registryOf(OcEngineApiBullet.class).put(textured.getNameKey(), textured);
        var plain = new OcEngineBullet("oc.testplugin.bullet.plain-shell", "plain shell", 0L);
        fx.engine.registryOf(OcEngineApiBullet.class).put(plain.getNameKey(), plain);

        var entries = service.registry("bullet", null).getBody();
        assertNotNull(entries);
        var entry = entries.stream()
                .filter(candidate -> candidate.getName().equals(textured.getNameKey()))
                .findFirst().orElseThrow();
        assertEquals("/public/oc/texture?kind=bullet&name=" + textured.getNameKey(),
                entry.getTextureUrl());
        assertEquals(BULLET_KEY, entry.getDisplayName(),
                "a bullet entry keeps the leading projection of every registry kind");
        var plainEntry = entries.stream()
                .filter(candidate -> candidate.getName().equals(plain.getNameKey()))
                .findFirst().orElseThrow();
        assertNull(plainEntry.getTextureUrl(), "a bullet type without a texture answers no link");

        var response = service.texture("bullet", textured.getNameKey());
        assertEquals(200, response.getStatusCode().value());
        assertEquals("image/svg+xml", String.valueOf(response.getHeaders().getContentType()));
        assertArrayEquals(Files.readAllBytes(svg), response.getBody());

        var missing = service.texture("bullet", plain.getNameKey());
        assertEquals(404, missing.getStatusCode().value());
    }
}
