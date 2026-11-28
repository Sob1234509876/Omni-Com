package io.github.sob1234509876.osc.client.eventbus;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.osc.client.api.OscLibraryProperty;
import lombok.Getter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.ToString;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.Nullable;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.WebSocketConnectionManager;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Event bus WebSocket client for osc-server's {@code /private/event-bus} endpoint, mirroring
 * the web-client {@code event-bus.ts} composable: a single connection, frames dispatched by
 * their {@code event} field to registered listeners, and automatic reconnection 3 seconds
 * after a drop (also after a failed open -- the Jakarta WebSocket handshake failure never
 * reaches handler callbacks, so a probe re-arms the open until the connection comes up).
 *
 * <p>Authentication happens in the handshake: the OSA JWT travels as the {@code token} query
 * parameter ({@code OscServerJwtFilter} accepts it beside the Bearer header). The server does
 * not replay offline events -- REST cursor pulls (e.g. {@code getMessages(before, ...)}) are
 * the catch-up mechanism, exactly as on the web-client side.
 *
 * <p>Frames are JSON text messages shaped {@code {"event":"<type>", ...}}; numeric values
 * arrive as {@link Integer}/{@code Long} per Jackson defaults. Known osc-server frame types
 * and payloads (see the server services):
 * <ul>
 *     <li>{@link #EVENT_MESSAGE} -- {@code chatId}/{@code roomId} + {@code message} (OscApiMessage)</li>
 *     <li>{@link #EVENT_REQUEST} -- {@code request} (OscApiRequest)</li>
 *     <li>{@link #EVENT_CHAT_DELETE} -- {@code chatId}</li>
 *     <li>{@link #EVENT_ROOM_DELETE} -- {@code roomId}</li>
 *     <li>{@link #EVENT_ROOM_UPDATE} -- {@code room} (OscApiRoom)</li>
 *     <li>{@link #EVENT_ROOM_USER_UPDATE} -- {@code roomId} + {@code roomUser} (OscApiRoomUser)</li>
 *     <li>{@link #EVENT_ROOM_MUTE} -- {@code roomId} + {@code roomUser}</li>
 *     <li>{@link #EVENT_ROOM_REMOVE} -- {@code roomId} + {@code roomUser}</li>
 * </ul>
 */
@Slf4j
@Getter
@ToString
@RequiredArgsConstructor
public class OscTemplateEventBus {

    public static final String EVENT_FIELD = "event";
    public static final String EVENT_MESSAGE = "message";
    public static final String EVENT_REQUEST = "request";
    public static final String EVENT_CHAT_DELETE = "chat-delete";
    public static final String EVENT_ROOM_DELETE = "room-delete";
    public static final String EVENT_ROOM_UPDATE = "room-update";
    public static final String EVENT_ROOM_USER_UPDATE = "room-user-update";
    public static final String EVENT_ROOM_MUTE = "room-mute";
    public static final String EVENT_ROOM_REMOVE = "room-remove";

    /** Shared daemon timer for reconnect/probe scheduling (FtpTemplate heartbeat pattern). */
    private static final Timer RECONNECT_TIMER = new Timer("osc-client-event-bus-reconnect", true);

    @NonNull
    private final ObjectMapper objectMapper = new ObjectMapper();

    @NonNull
    private final OscLibraryProperty config;

    /** event type to listeners; copy-on-write so dispatch never trips over (un)subscribers. */
    @NonNull
    private final Map<@NonNull String, @NonNull List<@NonNull Consumer<@NonNull Map<@NonNull String, @NonNull Object>>>> listeners = new ConcurrentHashMap<>();

    @ToString.Exclude
    @Nullable
    private String jwt;

    @Nullable
    private WebSocketConnectionManager manager;

    private final AtomicBoolean connected = new AtomicBoolean(false);

    private final AtomicBoolean manuallyDisconnected = new AtomicBoolean(false);

    /**
     * Generation counter: every connection attempt invalidates the timers of the previous
     * attempt, so at most one pending open path exists at any time (close-reconnect and the
     * failed-open probe both funnel through here and cancel each other).
     */
    private final AtomicLong generation = new AtomicLong();

    /**
     * Registers a listener for one event type (the frame's {@code event} field). The returned
     * handle follows the oc-collection {@code OccSubscription} semantics: closing twice is a
     * no-op, and a closed handle receives no further events of that type.
     */
    public @NonNull Subscription subscribe(@NonNull String event, @NonNull Consumer<@NonNull Map<@NonNull String, @NonNull Object>> listener) {
        var registered = listeners.computeIfAbsent(event, key -> new CopyOnWriteArrayList<>());
        registered.add(listener);
        return new Subscription(event, listener);
    }

    /** Connects to the event bus with the given OSA JWT (reconnects reuse it). */
    public void connect(@NonNull String jwt) {
        this.jwt = jwt;
        manuallyDisconnected.set(false);
        openConnection();
    }

    /** Closes the connection and stops all reconnection attempts. */
    public void disconnect() {
        manuallyDisconnected.set(true);
        closeManager();
    }

    /**
     * Opens the WebSocket connection. Protected so tests can stub the transport out; the real
     * implementation builds {@code ws(s)://...{pathPrefix}{eventBusPath}?token=<jwt>} from the
     * property (scheme switched like the web-client {@code resolveWsUrl}).
     */
    protected void openConnection() {
        var currentJwt = this.jwt;

        if (currentJwt == null || manuallyDisconnected.get())
            return;

        generation.incrementAndGet();
        closeManager();
        connected.set(false);

        manager = new WebSocketConnectionManager(new StandardWebSocketClient(), eventBusHandler(), websocketUrl(currentJwt));
        manager.start();

        var gen = generation.get();
        RECONNECT_TIMER.schedule(new TimerTask() {
            @Override
            public void run() {
                if (manuallyDisconnected.get() || generation.get() != gen || connected.get())
                    return;
                openConnection();
            }
        }, config.getReconnectDelay());
    }

    /** Called by the handler when the connection dropped; schedules the reconnect. */
    void onConnectionClosed() {
        closeManager();
        connected.set(false);

        if (manuallyDisconnected.get())
            return;

        // Bump the generation so pending probes from the dead connection die, then wait out
        // the reconnect delay exactly once (web-client's onclose -> 3s -> reopen).
        var gen = generation.incrementAndGet();
        RECONNECT_TIMER.schedule(new TimerTask() {
            @Override
            public void run() {
                if (manuallyDisconnected.get() || generation.get() != gen || connected.get())
                    return;
                openConnection();
            }
        }, config.getReconnectDelay());
    }

    /** Parses one text frame and delivers it to the listeners of its {@code event} type. */
    void dispatch(@NonNull String frame) {
        Map<@NonNull String, @NonNull Object> payload;
        try {
            payload = objectMapper.readValue(frame, new TypeReference<Map<String, Object>>() {});
        } catch (@NonNull IOException e) {
            log.warn("Ignored malformed event bus frame", e);
            return;
        }

        var event = payload.get(EVENT_FIELD);
        if (!(event instanceof String name)) {
            log.warn("Ignored event bus frame without an event field");
            return;
        }

        var registered = listeners.get(name);
        if (registered == null)
            return;

        for (var listener : registered) {
            try {
                listener.accept(payload);
            } catch (@NonNull Throwable t) {
                // One failing listener must not starve the others of the same frame.
                log.warn("Event bus listener for '" + name + "' failed", t);
            }
        }
    }

    @NonNull
    private TextWebSocketHandler eventBusHandler() {
        return new TextWebSocketHandler() {
            @Override
            public void afterConnectionEstablished(@NonNull WebSocketSession session) {
                connected.set(true);
                log.info("OSC event bus connected");
            }

            @Override
            protected void handleTextMessage(@NonNull WebSocketSession session, @NonNull TextMessage message) {
                dispatch(message.getPayload());
            }

            @Override
            public void handleTransportError(@NonNull WebSocketSession session, @NonNull Throwable exception) {
                // Mirror web-client's onerror -> close: the close callback drives the reconnect.
                log.warn("OSC event bus transport error", exception);
                try {
                    session.close(CloseStatus.SERVER_ERROR);
                } catch (@NonNull IOException ignored) {
                    // Closing again after an error is best-effort.
                }
            }

            @Override
            public void afterConnectionClosed(@NonNull WebSocketSession session, @NonNull CloseStatus status) {
                OscTemplateEventBus.this.onConnectionClosed();
            }
        };
    }

    @NonNull
    private String websocketUrl(@NonNull String jwt) {
        var http = config.getBaseUri();

        if (http.endsWith("/"))
            http = http.substring(0, http.length() - 1);

        String ws;
        if (http.startsWith("https://"))
            ws = "wss://" + http.substring("https://".length());
        else if (http.startsWith("http://"))
            ws = "ws://" + http.substring("http://".length());
        else
            ws = http;

        return ws + config.getPathPrefix() + config.getEventBusPath() + "?token=" + URLEncoder.encode(jwt, StandardCharsets.UTF_8);
    }

    private void closeManager() {
        var current = manager;
        manager = null;
        if (current != null)
            current.stop();
    }

    /** AutoCloseable unsubscribe handle with idempotent {@link #close()}. */
    public class Subscription implements AutoCloseable {

        @NonNull
        private final String event;

        @NonNull
        private final Consumer<@NonNull Map<@NonNull String, @NonNull Object>> listener;

        private final AtomicBoolean closed = new AtomicBoolean(false);

        private Subscription(@NonNull String event, @NonNull Consumer<@NonNull Map<@NonNull String, @NonNull Object>> listener) {
            this.event = event;
            this.listener = listener;
        }

        @Override
        public void close() {
            if (!closed.compareAndSet(false, true))
                return;

            var registered = listeners.get(event);
            if (registered != null) {
                registered.remove(listener);
                if (registered.isEmpty())
                    listeners.remove(event, registered);
            }
        }

        /** @return whether {@link #close()} has already been called on this handle. */
        public boolean isClosed() {
            return closed.get();
        }

    }

}
