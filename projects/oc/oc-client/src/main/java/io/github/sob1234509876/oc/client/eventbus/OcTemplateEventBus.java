package io.github.sob1234509876.oc.client.eventbus;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.client.api.OcLibraryProperty;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Event bus WebSocket client for oc-server's {@code /private/event-bus} endpoint, mirroring the
 * sibling {@code OscTemplateEventBus}: a single connection, frames dispatched by their
 * {@code event} field to registered listeners, and automatic reconnection after a drop (also
 * after a failed open -- the Jakarta WebSocket handshake failure never reaches handler
 * callbacks, so a probe re-arms the open until the connection comes up).
 *
 * <p>Authentication happens in the handshake: the OSA JWT travels as the {@code token} query
 * parameter ({@code OcServerJwtFilter} accepts it beside the Bearer header). Unlike osc (whose
 * server never reads inbound frames), oc narrows the per-session interest with one inbound JSON
 * frame {@code {"event":"subscribe","dimensionId":n}} via {@link #subscribe(long)}; until such
 * a frame arrives a session receives every dimension, and the server drops the interest set
 * when the session dies, so every (re)connect re-sends one frame per stored dimension.
 *
 * <p>Frames are JSON text messages shaped {@code {"event":"<type>", ...}}; numeric values
 * arrive as {@link Integer}/{@code Long} per Jackson defaults. Known oc-server frame types and
 * payloads (see the server engine/tick services):
 * <ul>
 *     <li>{@link #EVENT_ENTITY_UPDATE} -- {@code changes} (change lines: id/typeName/kind/position/health/shield) + {@code tick}</li>
 *     <li>{@link #EVENT_CHUNK} -- {@code dimensionId} + {@code x} + {@code y} (first time a chunk is observed)</li>
 *     <li>{@link #EVENT_INSTRUCTION_UPDATE} -- {@code name} + {@code state} ("registered" or "cancelled")</li>
 * </ul>
 */
@Slf4j
@Getter
@ToString
@RequiredArgsConstructor
public class OcTemplateEventBus {

    public static final String EVENT_FIELD = "event";
    public static final String EVENT_ENTITY_UPDATE = "entity-update";
    public static final String EVENT_CHUNK = "chunk";
    public static final String EVENT_INSTRUCTION_UPDATE = "instruction-update";
    public static final String SUBSCRIBE_EVENT = "subscribe";
    public static final String DIMENSION_ID_FIELD = "dimensionId";

    /** Shared daemon timer for reconnect/probe scheduling (FtpTemplate heartbeat pattern). */
    private static final Timer RECONNECT_TIMER = new Timer("oc-client-event-bus-reconnect", true);

    @NonNull
    private final ObjectMapper objectMapper = new ObjectMapper();

    @NonNull
    private final OcLibraryProperty config;

    /** event type to listeners; copy-on-write so dispatch never trips over (un)subscribers. */
    @NonNull
    private final Map<@NonNull String, @NonNull List<@NonNull Consumer<@NonNull Map<@NonNull String, @NonNull Object>>>> listeners = new ConcurrentHashMap<>();

    /** Dimension interest re-declared on every (re)connect; empty means "every dimension". */
    @NonNull
    private final Set<@NonNull Long> subscribedDimensions = new CopyOnWriteArraySet<>();

    @ToString.Exclude
    @Nullable
    private String jwt;

    @ToString.Exclude
    @Nullable
    private volatile WebSocketSession session;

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

    /**
     * Narrows the session's interest to one dimension by sending the inbound
     * {@code {"event":"subscribe","dimensionId":n}} frame. The dimension is remembered and
     * re-declared on every (re)connect, because the server drops the interest set with the
     * session; an empty interest (nothing subscribed yet) means the server pushes every
     * dimension. The server has no unsubscribe frame -- disconnecting is the reset.
     */
    public void subscribe(long dimensionId) {
        subscribedDimensions.add(dimensionId);
        sendSubscribeFrame(dimensionId);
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

    /**
     * Re-sends one subscribe frame per stored dimension. Called after every (re)connect
     * because the server forgets the interest set together with the session; package-visible
     * so tests can exercise it without a transport.
     */
    void resendSubscriptions() {
        for (var dimensionId : subscribedDimensions)
            sendSubscribeFrame(dimensionId);
    }

    /** Called by the handler once the session is live; stores it and re-declares the interest. */
    void onConnectionEstablished(@NonNull WebSocketSession established) {
        this.session = established;
        connected.set(true);
        log.info("OC event bus connected");
        resendSubscriptions();
    }

    /** Called by the handler when the connection dropped; schedules the reconnect. */
    void onConnectionClosed() {
        this.session = null;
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

    /** Serializes the inbound subscribe frame and hands it to {@link #sendText(String)}. */
    private void sendSubscribeFrame(long dimensionId) {
        var frame = new LinkedHashMap<@NonNull String, @NonNull Object>();
        frame.put(EVENT_FIELD, SUBSCRIBE_EVENT);
        frame.put(DIMENSION_ID_FIELD, dimensionId);

        String json;
        try {
            json = objectMapper.writeValueAsString(frame);
        } catch (@NonNull JsonProcessingException e) {
            // A map of two plain values never fails to serialize.
            throw new RuntimeException(e);
        }
        sendText(json);
    }

    /**
     * Sends one text frame over the live session (synchronized like the server-side push);
     * drops the frame with a warning when the bus is not connected, where the next (re)connect
     * re-declares the interest anyway. Protected so tests can capture the outbound frames.
     */
    protected void sendText(@NonNull String json) {
        var current = session;

        if (current == null || !current.isOpen()) {
            log.warn("Dropping inbound event bus frame, the bus is not connected");
            return;
        }

        try {
            synchronized (current) {
                current.sendMessage(new TextMessage(json));
            }
        } catch (@NonNull IOException e) {
            log.warn("Failed to send inbound event bus frame", e);
        }
    }

    @NonNull
    private TextWebSocketHandler eventBusHandler() {
        return new TextWebSocketHandler() {
            @Override
            public void afterConnectionEstablished(@NonNull WebSocketSession established) {
                OcTemplateEventBus.this.onConnectionEstablished(established);
            }

            @Override
            protected void handleTextMessage(@NonNull WebSocketSession webSocketSession, @NonNull TextMessage message) {
                dispatch(message.getPayload());
            }

            @Override
            public void handleTransportError(@NonNull WebSocketSession webSocketSession, @NonNull Throwable exception) {
                // Mirror web-client's onerror -> close: the close callback drives the reconnect.
                log.warn("OC event bus transport error", exception);
                try {
                    webSocketSession.close(CloseStatus.SERVER_ERROR);
                } catch (@NonNull IOException ignored) {
                    // Closing again after an error is best-effort.
                }
            }

            @Override
            public void afterConnectionClosed(@NonNull WebSocketSession webSocketSession, @NonNull CloseStatus status) {
                OcTemplateEventBus.this.onConnectionClosed();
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
