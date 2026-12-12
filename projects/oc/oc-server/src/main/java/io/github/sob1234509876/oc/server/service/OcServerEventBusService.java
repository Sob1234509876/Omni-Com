package io.github.sob1234509876.oc.server.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntity;
import io.github.sob1234509876.oc.server.security.OcServerUserHandshakeInterceptor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

// The websocket event bus: keeps the userId to open sessions table from osc-server and adds a
// per-session dimension interest set. Unlike osc (which never reads inbound frames), a client
// narrows its interest with one inbound JSON frame {"event":"subscribe","dimensionId":n}; until
// such a frame arrives the session receives every dimension, so plain clients and tests stay
// simple. Frames without dimension routing (instruction updates) are broadcast to every session.
//
// The subscribe frame is also the snapshot point: right after the interest is registered the
// session gets one {"event":"snapshot","dimensionId":n,"tick":t,"entities":[...]} frame so a
// (re)subscriber learns the entities that already exist. The entities come from the snapshot
// supplier wired at assembly — a function into the engine service's live enumeration, kept
// indirect on purpose: the engine service's tick push needs this bus, so the bus must not need
// the engine service bean (a direct reference is a construction cycle).
@SuppressWarnings("SynchronizationOnLocalVariableOrMethodParameter")
@Slf4j
@EqualsAndHashCode(callSuper = true)
@Data
@RequiredArgsConstructor
public class OcServerEventBusService extends TextWebSocketHandler {

    public static final String SUBSCRIBE_EVENT = "subscribe";
    public static final String SNAPSHOT_EVENT = "snapshot";
    public static final String DIMENSION_ID_FIELD = "dimensionId";
    public static final String TICK_FIELD = "tick";
    public static final String ENTITIES_FIELD = "entities";

    // One dimension snapshot's content: the engine tick the entity list was read at plus the
    // entity DTOs of the dimension's loaded chunks. A tick the caller cannot see yet is fine —
    // the frame only anchors the client's own catch-up point.
    public record OcServerDimensionSnapshot(long tick, @NonNull List<@NonNull OcServerApiEntity> entities) {
    }

    @NonNull
    private ObjectMapper objectMapper;

    // The dimension snapshot supplier (bound to the engine service's snapshotOfDimension at
    // assembly); resolved lazily per subscribe frame, never at construction.
    @NonNull
    private Function<@NonNull Long, @NonNull OcServerDimensionSnapshot> snapshots;

    @NonNull
    private Map<@NonNull Long, @NonNull Set<@NonNull WebSocketSession>> sessions = new ConcurrentHashMap<>();

    // Session to subscribed dimension ids; an absent or empty set means "every dimension".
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
        sendSnapshot(session, number.longValue());
    }

    // Serializes the frame once and pushes it to every open session of the user whose interest set
    // is empty (subscribed to everything) or intersects the frame's dimension ids; an empty
    // dimensionIds means a dimension-less broadcast frame that everyone receives.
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

    // Broadcasts one frame to every connected user with the given dimension interest; an empty
    // dimensionIds means a dimension-less frame everyone receives.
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

    // Answers the fresh subscription with the current snapshot of the dimension, to the
    // subscribing session only (the incremental frames that follow route by interest like every
    // other push). A supplier failure — an unknown dimension id is the realistic one — is
    // logged and answered with no snapshot rather than tearing the session down: the
    // interest set is already registered and the next subscribe retry re-asks.
    private void sendSnapshot(@NonNull WebSocketSession session, long dimensionId) {
        OcServerDimensionSnapshot snapshot;
        try {
            snapshot = snapshots.apply(dimensionId);
        } catch (@NonNull RuntimeException e) {
            log.warn("Failed to build the subscription snapshot for dimension {}", dimensionId, e);
            return;
        }

        var frame = new LinkedHashMap<String, Object>();
        frame.put("event", SNAPSHOT_EVENT);
        frame.put(DIMENSION_ID_FIELD, dimensionId);
        frame.put(TICK_FIELD, snapshot.tick());
        frame.put(ENTITIES_FIELD, snapshot.entities());

        String json;
        try {
            json = objectMapper.writeValueAsString(frame);
        } catch (@NonNull JsonProcessingException e) {
            throw new RuntimeException(e);
        }

        try {
            synchronized (session) {
                if (session.isOpen())
                    session.sendMessage(new TextMessage(json));
            }
        } catch (@NonNull IOException e) {
            log.warn("Failed to push the subscription snapshot to session {}", session.getId(), e);
        }
    }

    // The handshake interceptor resolves the lightweight principal to the player id once; the
    // bus never needs the full OcServerApiPlayer extension.
    private long userId(@NonNull WebSocketSession session) {
        var principal = session.getAttributes()
                .get(OcServerUserHandshakeInterceptor.OC_USER_ATTRIBUTE);

        if (principal instanceof Long id)
            return id;

        throw new RuntimeException("WebSocket session has no OC player principal");
    }

}
