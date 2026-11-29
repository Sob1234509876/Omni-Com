package io.github.sob1234509876.oc.server.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.server.api.player.OcApiPlayer;
import io.github.sob1234509876.oc.server.security.OcServerUserHandshakeInterceptor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The websocket event bus: keeps the userId to open sessions table from osc-server and adds a
 * per-session dimension interest set. Unlike osc (which never reads inbound frames), a client
 * narrows its interest with one inbound JSON frame {@code {"event":"subscribe","dimensionId":n}};
 * until such a frame arrives the session receives every dimension, so plain clients and tests stay
 * simple. Frames without dimension routing (instruction updates) are broadcast to every session.
 */
@SuppressWarnings("SynchronizationOnLocalVariableOrMethodParameter")
@Slf4j
@EqualsAndHashCode(callSuper = true)
@Data
@RequiredArgsConstructor
@Service
public class OcServerEventBusService extends TextWebSocketHandler {

    public static final String SUBSCRIBE_EVENT = "subscribe";
    public static final String DIMENSION_ID_FIELD = "dimensionId";

    @NonNull
    private ObjectMapper objectMapper;

    @NonNull
    private Map<@NonNull Long, @NonNull Set<@NonNull WebSocketSession>> sessions = new ConcurrentHashMap<>();

    /** Session to subscribed dimension ids; an absent or empty set means "every dimension". */
    @NonNull
    private Map<@NonNull WebSocketSession, @NonNull Set<@NonNull Long>> dimensionSubscriptions = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(@NonNull WebSocketSession session) {
        sessions.computeIfAbsent(userId(session), k -> ConcurrentHashMap.newKeySet())
                .add(session);
    }

    @Override
    public void afterConnectionClosed(@NonNull WebSocketSession session, @NonNull CloseStatus status) {
        var set = sessions.get(userId(session));

        if (set == null)
            return;

        set.remove(session);
        dimensionSubscriptions.remove(session);

        if (set.isEmpty())
            sessions.remove(userId(session));
    }

    @Override
    public void handleTextMessage(@NonNull WebSocketSession session, @NonNull TextMessage message) {
        Map<?, ?> frame;
        try {
            frame = objectMapper.readValue(message.getPayload(), Map.class);
        } catch (@NonNull Exception e) {
            log.warn("Ignored malformed event bus frame from session {}", session.getId(), e);
            return;
        }

        if (!SUBSCRIBE_EVENT.equals(frame.get("event")))
            return;

        var dimensionId = frame.get(DIMENSION_ID_FIELD);

        if (!(dimensionId instanceof Number number))
            return;

        dimensionSubscriptions.computeIfAbsent(session, k -> ConcurrentHashMap.newKeySet())
                .add(number.longValue());
    }

    /**
     * Serializes the frame once and pushes it to every open session of the user whose interest set
     * is empty (subscribed to everything) or intersects the frame's dimension ids; an empty
     * {@code dimensionIds} means a dimension-less broadcast frame that everyone receives.
     */
    public void push(@NonNull Long userId, @NonNull Collection<@NonNull Long> dimensionIds, @NonNull Map<@NonNull String, @NonNull Object> event) {
        var set = sessions.get(userId);

        if (set == null)
            return;

        String json;
        try {
            json = objectMapper.writeValueAsString(event);
        } catch (@NonNull JsonProcessingException e) {
            throw new RuntimeException(e);
        }

        for (var session : set) {
            if (!interested(session, dimensionIds))
                continue;

            try {
                synchronized (session) {
                    if (session.isOpen())
                        session.sendMessage(new TextMessage(json));
                }
            } catch (@NonNull IOException e) {
                log.warn("Failed to push event to user {}", userId, e);
            }
        }
    }

    /**
     * Broadcasts one frame to every connected user with the given dimension interest; an empty
     * {@code dimensionIds} means a dimension-less frame everyone receives.
     */
    public void push(@NonNull Collection<@NonNull Long> dimensionIds, @NonNull Map<@NonNull String, @NonNull Object> event) {
        for (var userId : sessions.keySet()) {
            push(userId, dimensionIds, event);
        }
    }

    private boolean interested(@NonNull WebSocketSession session, @NonNull Collection<@NonNull Long> dimensionIds) {
        if (dimensionIds.isEmpty())
            return true;

        var subscribed = dimensionSubscriptions.get(session);

        if (subscribed == null || subscribed.isEmpty())
            return true;

        for (var dimensionId : dimensionIds) {
            if (subscribed.contains(dimensionId))
                return true;
        }

        return false;
    }

    private long userId(@NonNull WebSocketSession session) {
        var principal = session.getAttributes()
                .get(OcServerUserHandshakeInterceptor.OC_USER_ATTRIBUTE);

        if (principal instanceof OcApiPlayer player)
            return player.getId();

        throw new RuntimeException("WebSocket session has no OC player principal");
    }

}
