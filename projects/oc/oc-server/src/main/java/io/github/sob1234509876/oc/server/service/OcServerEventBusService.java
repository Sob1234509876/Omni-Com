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
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

// The websocket event bus: keeps the userId to open sessions table from osc-server and adds a
// per-session dimension interest set. Unlike osc (which never reads inbound frames), a client
// narrows its interest with one inbound JSON frame {"event":"subscribe","dimensionId":n}; until
// such a frame arrives the session receives every dimension, so plain clients and tests stay
// simple. Frames without dimension routing (chunk and portal updates) are broadcast to every session.
//
// Sending is asynchronous: push() runs on the tick thread (and REST threads), so it only
// serializes the frame, filters by interest and queues the serialized frame on each target
// session. Every session owns a small ordered FIFO drained by the bounded sender pool: frames
// pushed for one session always arrive in push order, and every frame of one tick
// (entity-changed, bullets, order-update) reaches a healthy client. The old per-session
// in-flight skip silently dropped one of two frames racing for the same session, which made
// units and bullets stutter. A slow client's TCP backpressure parks one sender thread and backs
// up its session queue; when that per-session queue is full, further frames are dropped and
// counted, and enough consecutive drops tear the link down instead of queueing unboundedly
// behind a wedged peer. A failed send closes and removes the dead session.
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

    // Sender-pool tasks queued at once; beyond it a push is rejected and that session's queued
    // backlog is dropped with a log line (backpressure never reaches the tick thread).
    public static final int SEND_QUEUE_LIMIT = 256;

    // Frames one session may queue behind its in-flight send. Small on purpose: a healthy link
    // drains in microseconds, so this only matters when a send stalls; at 10 Hz it is ~1.6s of
    // backlog before frames start dropping for that session.
    public static final int SESSION_QUEUE_LIMIT = 16;

    // Consecutive full-queue drops after which a session is disconnected: a link that cannot
    // drain its queue for this many pushes is wedged past recovery. 60 drops (~6s of pushes)
    // absorbs a heavy client's GC pause or a long main-thread render block — a live browser tab
    // stalls for a second now and then; only a genuinely dead TCP link stays backed up this long.
    public static final int SEND_SKIP_DISCONNECT_ROUNDS = 60;

    // One session's sender bookkeeping: queue holds the frames waiting behind the in-flight send
    // (drained in FIFO order), draining marks that exactly one sender thread is consuming it,
    // skippedRounds counts the consecutive full-queue drops that end in a disconnect.
    private static final class OcServerSendState {

        private final Deque<String> queue = new ArrayDeque<>();
        private boolean draining;
        private final AtomicInteger skippedRounds = new AtomicInteger();
    }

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

    // Per-session sender bookkeeping; an entry lives as long as the session can still be sent to.
    @NonNull
    private Map<@NonNull WebSocketSession, @NonNull OcServerSendState> sendStates = new ConcurrentHashMap<>();

    // The bounded sender pool. A handful of threads on purpose, not one: a single sender would
    // let one wedged TCP link park the whole pipeline (no other session could drain), while a few
    // threads isolate the wedge to its own session until the drop counter tears that link down.
    // Tests swap this for a direct executor to stay deterministic.
    @NonNull
    private ExecutorService sendExecutor = newSendExecutor();

    @Override
    public void afterConnectionEstablished(@NonNull WebSocketSession session) {
        sessions.computeIfAbsent(userId(session), k -> ConcurrentHashMap.newKeySet())
                .add(session);
    }

    @Override
    public void afterConnectionClosed(@NonNull WebSocketSession session, @NonNull CloseStatus status) {
        sendStates.remove(session);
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

    // Serializes the frame once and enqueues it for every open session of the user whose interest
    // set is empty (subscribed to everything) or intersects the frame's dimension ids; an empty
    // dimensionIds means a dimension-less broadcast frame that everyone receives. Caller thread
    // work stops after the interest filter: the send (and its backpressure) happens on the
    // sender pool.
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
            if (interested(session, dimensionIds))
                enqueueSession(session, userId, json);
        }
    }

    // Broadcasts one frame to every connected user with the given dimension interest; an empty
    // dimensionIds means a dimension-less frame everyone receives.
    public void push(@NonNull Collection<@NonNull Long> dimensionIds, @NonNull Map<@NonNull String, @NonNull Object> event) {
        for (var userId : sessions.keySet()) {
            push(userId, dimensionIds, event);
        }
    }

    // Queues one serialized frame on its session's ordered FIFO and makes sure a sender thread is
    // draining it. The enqueue happens on the caller thread, so frames pushed for the same session
    // from one tick's pushFrames() keep their push order (entity-changed, bullets, tick frames,
    // order frames) even though the draining runs on the pool. A full per-session queue drops the
    // frame and counts toward the wedged-link disconnect; a full executor queue (too many sessions
    // draining at once) drops the session's backlog with a log line — backpressure never reaches
    // the tick thread.
    private void enqueueSession(@NonNull WebSocketSession session, long userId,
            @NonNull String json) {
        var state = sendStates.computeIfAbsent(session, key -> new OcServerSendState());
        boolean schedule = false;
        int skipped = -1;

        synchronized (state) {
            if (state.queue.size() < SESSION_QUEUE_LIMIT) {
                state.queue.addLast(json);

                if (!state.draining) {
                    state.draining = true;
                    schedule = true;
                }
            } else {
                skipped = state.skippedRounds.incrementAndGet();
            }
        }

        if (skipped >= 0) {
            if (skipped >= SEND_SKIP_DISCONNECT_ROUNDS) {
                log.warn("Disconnecting the wedged session {} of user {} after {} dropped "
                        + "send rounds", session.getId(), userId, skipped);
                dropSession(session, userId);
            }
            return;
        }

        if (!schedule)
            return;

        try {
            sendExecutor.execute(() -> drainSession(userId, session, state));
        } catch (@NonNull RejectedExecutionException e) {
            log.warn("Dropped the queued event frames for user {}: the send queue is full", userId);
            synchronized (state) {
                state.queue.clear();
                state.draining = false;
            }
        }
    }

    // The sender-pool body: drains one session's FIFO in order. Only the thread that flipped
    // draining true runs this loop, so sends for one session never interleave. A failed send
    // closes and removes the dead session immediately; a drop from another thread (wedged link or
    // closed session) empties the queue and ends the loop.
    private void drainSession(long userId, @NonNull WebSocketSession session,
            @NonNull OcServerSendState state) {
        while (true) {
            String next;

            synchronized (state) {
                next = state.queue.pollFirst();

                if (next == null) {
                    state.draining = false;
                    return;
                }
            }

            if (sendStates.get(session) != state) {
                synchronized (state) {
                    state.queue.clear();
                    state.draining = false;
                }
                return;
            }

            try {
                synchronized (session) {
                    if (session.isOpen())
                        session.sendMessage(new TextMessage(next));
                }
                state.skippedRounds.set(0);
            } catch (@NonNull IOException e) {
                log.warn("Event push to user {} failed; the session is closed", userId, e);
                dropSession(session, userId);
                synchronized (state) {
                    state.queue.clear();
                    state.draining = false;
                }
                return;
            }
        }
    }

    // Closes one session and scrubs it from every table (sender bookkeeping, the user's session
    // set, its interest set); idempotent, safe against a close that also fails.
    private void dropSession(@NonNull WebSocketSession session, long userId) {
        var state = sendStates.remove(session);

        if (state != null) {
            synchronized (state) {
                state.queue.clear();
                state.draining = false;
            }
        }

        try {
            session.close(CloseStatus.SESSION_NOT_RELIABLE);
        } catch (@NonNull IOException e) {
            log.warn("Closing the failed session {} also failed", session.getId(), e);
        }

        var set = sessions.get(userId);

        if (set != null) {
            set.remove(session);

            if (set.isEmpty())
                sessions.remove(userId, set);
        }

        dimensionSubscriptions.remove(session);
    }

    // The production sender pool: fixed threads over a hard-capped queue with the default abort
    // policy — the rejection is the drop signal enqueueSession translates into a log line.
    @NonNull
    private static ExecutorService newSendExecutor() {
        return new ThreadPoolExecutor(4, 4, 60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(SEND_QUEUE_LIMIT),
                runnable -> {
                    var thread = new Thread(runnable, "oc-server-ws-send");
                    thread.setDaemon(true);
                    return thread;
                });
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
