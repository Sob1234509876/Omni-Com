package io.github.sob1234509876.oc.plugin.test;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.server.service.OcServerEventBusService;
import io.github.sob1234509876.osa.api.OsaApiJwtTokenFilter;
import io.github.sob1234509876.osa.api.OsaApiUser;
import io.github.sob1234509876.osa.api.OsaApiUserDao;
import io.github.sob1234509876.osa.server.security.filter.OsaServerJwtFilter;
import io.github.sob1234509876.osa.server.service.OsaServerUtilityService;
import io.github.sob1234509876.osc.server.service.OscServerEventBusService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.security.web.SecurityFilterChain;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The real single-process launch, exactly what main boots: one context on the launcher's own
// port 8080 with the OSA, OC and OSC faces behind one security chain. It needs the same live
// infrastructure the standalone servers need - a MongoDB on localhost:27017 (the world document
// restore and the user round trip) and an FTP server on localhost:21 (the FtpTemplate connects
// at boot) - and nothing else may hold port 8080 while it runs, so it is gated on an environment
// variable: CI must not depend on external services. With both up, run it by hand:
//   OC_LIVE_INFRA=true gradlew :projects:oc:oc-plugin-test:test --tests '*OcPluginDevServerTest'
// The gate is a switch rather than @Disabled so the suite runs unmodified. The same assembly
// without any infrastructure is OcPluginDevServerAssemblyTest.
@EnabledIfEnvironmentVariable(named = "OC_LIVE_INFRA", matches = "true")
class OcPluginDevServerTest {

    private static final String BASE = "http://localhost:8080";
    private static final String OC_EVENT_BUS = "/private/oc/event-bus";
    private static final String OSC_EVENT_BUS = "/private/event-bus";
    private static final String PASSWORD = "launcher-live-test";
    private static final String CONTENT = "merged-launch-live-test";
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Test
    @DisplayName("单进程真启动：三家共用一个上下文，恰好一对 OSA 的过滤器和链，插件登记内容")
    void bootsOneProcessWithAllServersAndRegistersThePlugin() {
        try (ConfigurableApplicationContext context = OcPluginDevServer.start()) {
            var engine = context.getBean(OcEngine.class);

            // The plugin registered after the refresh: its instance is a singleton and its
            // content landed in the live engine registries.
            assertNotNull(context.getBean("test-content"));
            assertTrue(engine.registryOf(OcEngineApiEntity.class).containsKey("player"));

            // The merge keeps exactly one JWT filter, and it is OSA's.
            assertEquals(1, context.getBeanNamesForType(OsaApiJwtTokenFilter.class).length);
            assertInstanceOf(OsaServerJwtFilter.class, context.getBean(OsaApiJwtTokenFilter.class));

            // ... and exactly one catch-all security chain.
            assertEquals(1, context.getBeanNamesForType(SecurityFilterChain.class).length);

            // All three faces are up in the one context, the service-side OSA beans the login
            // path needs included.
            assertNotNull(context.getBean("ocServerOsaJwksService"));
            assertNotNull(context.getBean("osaServerLoginController"));
            assertNotNull(context.getBean("userDao"));
            assertNotNull(context.getBean("daoUserDetailsService"));
            assertNotNull(context.getBean("oscServerReadController"));

            // OC is read last, so the merged template is its db oc one.
            assertEquals("oc", context.getBean(MongoTemplate.class).getDb().getName());
        }
    }

    @Test
    @DisplayName("合并端口 8080：三家公开端点可访问、私有无 token 被拒、带 token 可用、两条事件总线用 ?token= 握手成功")
    void servesAllThreeFacesOnOnePort() throws Exception {
        try (ConfigurableApplicationContext context = OcPluginDevServer.start()) {
            var sender = temporaryUser(context);
            // initializeSafeUser mints ids from the wall clock: make sure the second one differs.
            while (System.currentTimeMillis() <= sender.getId())
                Thread.sleep(2);
            var receiver = temporaryUser(context);

            var sockets = new ArrayList<WebSocket>();
            long chatId = 0;
            long roomId = 0;

            try {
                var http = HttpClient.newBuilder()
                        .version(HttpClient.Version.HTTP_1_1)
                        .build();

                // Public: one endpoint per server.
                assertEquals(200, get(http, "/public/osa/profile?id=" + sender.getId(), null).statusCode(), "OSA public");
                assertEquals(200, get(http, "/public/oc/ping", null).statusCode(), "OC public");
                assertEquals(200, get(http, "/public/search/room?name=" + CONTENT, null).statusCode(), "OSC public");

                // Private without a token: refused on every face.
                assertEquals(403, get(http, "/private/osa/whoami", null).statusCode(), "OSA private, anonymous");
                assertEquals(403, get(http, "/private/oc/player", null).statusCode(), "OC private, anonymous");
                assertEquals(403, get(http, "/private/rooms", null).statusCode(), "OSC private, anonymous");

                // Both event buses refuse a handshake without a token.
                assertTrue(handshakeRefused(http, OC_EVENT_BUS), "OC event bus, anonymous");
                assertTrue(handshakeRefused(http, OSC_EVENT_BUS), "OSC event bus, anonymous");

                // Private with a token OSA signed in this process.
                var senderToken = login(http, sender);
                var receiverToken = login(http, receiver);

                assertEquals(200, get(http, "/private/osa/whoami", senderToken).statusCode(), "OSA private");
                assertEquals(200, get(http, "/private/oc/player", senderToken).statusCode(), "OC private");
                assertEquals(200, get(http, "/private/rooms", senderToken).statusCode(), "OSC private");

                // Both event buses accept the handshake through ?token= and resolve the
                // principal to the sender's id: the handshake interceptors ran under OSA's filter.
                sockets.add(openEventBus(http, OC_EVENT_BUS, senderToken, new WebSocket.Listener() {
                }));
                assertTrue(awaitsSession(context.getBean(OcServerEventBusService.class).getSessions(), sender.getId()),
                        "OC event bus session");

                var frames = new FrameCollector();
                sockets.add(openEventBus(http, OSC_EVENT_BUS, receiverToken, frames));
                assertTrue(awaitsSession(context.getBean(OscServerEventBusService.class).getSessions(), receiver.getId()),
                        "OSC event bus session");

                // OSC end to end: the sender's message is pushed to the receiver's session
                // (the message type is the enum constant's name, as the web client sends it).
                var sent = post(http, "/private/upload-message?userId=" + receiver.getId()
                        + "&type=TEXT&content=" + CONTENT, senderToken);
                assertEquals(200, sent.statusCode(), "upload-message: " + sent.body());

                var objectMapper = context.getBean(ObjectMapper.class);
                var frame = objectMapper.readTree(frames.firstFrame.get(10, TimeUnit.SECONDS));
                chatId = objectMapper.readTree(sent.body()).path("chatId").asLong();

                assertEquals("message", frame.path("event").asText(), "pushed frame");
                assertEquals(chatId, frame.path("chatId").asLong(), "pushed frame");
                assertEquals(CONTENT, frame.path("message").path("content").asText(), "pushed frame");

                // OSC's DTOs carry java.time.Instant fields: both the pushed frame and an MVC
                // response body must serialize them, which the merged mapper (not OC's bare one)
                // provides.
                Instant.parse(frame.path("message").path("createTime").asText());

                var created = post(http, "/private/room/create-room?name=" + CONTENT, senderToken);
                assertEquals(200, created.statusCode(), "create-room: " + created.body());

                var room = objectMapper.readTree(created.body());
                roomId = room.path("id").asLong();
                Instant.parse(room.path("createTime").asText());
                assertEquals(200, get(http, "/public/room?id=" + roomId, null).statusCode(), "room by id");
            } finally {
                for (var socket : sockets)
                    socket.abort();
                removeTemporaryUser(context, sender);
                removeTemporaryUser(context, receiver);

                var mongo = context.getBean(MongoTemplate.class);

                if (chatId != 0) {
                    mongo.remove(new Query(Criteria.where("chatId").is(chatId)), "message");
                    mongo.remove(new Query(Criteria.where("_id").is(chatId)), "chat");
                }

                if (roomId != 0) {
                    mongo.remove(new Query(Criteria.where("_id").is(roomId)), "room");
                    mongo.remove(new Query(Criteria.where("roomId").is(roomId)), "roomUser");
                }
            }
        }
    }

    // A throwaway OSA account for the token round trip, created through the context's own
    // services the way a registration would; removed again with whatever the lazy-create
    // services provisioned for it, so the dev database is left as it was.
    private static OsaApiUser temporaryUser(ConfigurableApplicationContext context) {
        var user = new OsaApiUser();

        user.setUsername("launcher-live-test");
        user.setPassword(PASSWORD);
        context.getBean(OsaServerUtilityService.class).initializeSafeUser(user);
        return context.getBean(OsaApiUserDao.class).save(user);
    }

    private static void removeTemporaryUser(ConfigurableApplicationContext context, OsaApiUser user) {
        var id = user.getId();

        context.getBean(OsaApiUserDao.class).deleteById(id);

        var mongo = context.getBean(MongoTemplate.class);
        mongo.remove(new Query(Criteria.where("_id").is(id)), "chatUser");
        mongo.remove(new Query(Criteria.where("_id").is(id)), "player");
    }

    private static String login(HttpClient http, OsaApiUser user) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(BASE + "/anonymous/osa/login"))
                .timeout(TIMEOUT)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("id=" + user.getId() + "&password=" + PASSWORD))
                .build();
        var response = http.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode(), "login: " + response.body());
        return response.body();
    }

    private static HttpResponse<String> get(HttpClient http, String path, String token) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(BASE + path))
                .timeout(TIMEOUT)
                .GET();

        if (token != null)
            request.header("Authorization", "Bearer " + token);

        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> post(HttpClient http, String path, String token) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(BASE + path))
                .timeout(TIMEOUT)
                .header("Authorization", "Bearer " + token)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static WebSocket openEventBus(HttpClient http, String path, String token, WebSocket.Listener listener) {
        var uri = URI.create("ws://localhost:8080" + path + "?token=" + token);
        return http.newWebSocketBuilder()
                .buildAsync(uri, listener)
                .join();
    }

    // True when the server rejects the upgrade; a socket that slipped through is returned to the
    // caller so it can be aborted.
    private static boolean handshakeRefused(HttpClient http, String path) {
        try {
            openEventBus(http, path, "", new WebSocket.Listener() {
            }).abort();
            return false;
        } catch (CompletionException e) {
            return e.getCause() instanceof WebSocketHandshakeException;
        }
    }

    // The event buses keep their sessions per user id: a session showing up for the id proves the
    // handshake resolved the principal through OSA's filter.
    private static boolean awaitsSession(Map<Long, ?> sessions, long userId) throws InterruptedException {
        var deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);

        while (System.nanoTime() < deadline) {
            if (sessions.containsKey(userId))
                return true;

            Thread.sleep(50);
        }

        return false;
    }

    // Collects the text frames of one websocket; the first complete one is what a test awaits.
    private static final class FrameCollector implements WebSocket.Listener {

        private final CompletableFuture<String> firstFrame = new CompletableFuture<>();

        private final StringBuilder partial = new StringBuilder();

        @Override
        public CompletableFuture<Void> onText(WebSocket webSocket, CharSequence data, boolean last) {
            partial.append(data);

            if (last)
                firstFrame.complete(partial.toString());

            webSocket.request(1);
            return null;
        }

    }

}
