package io.github.sob1234509876.oc.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntity;
import io.github.sob1234509876.oc.server.security.OcServerUserHandshakeInterceptor;
import io.github.sob1234509876.oc.server.service.OcServerCommandRejected;
import io.github.sob1234509876.oc.server.service.OcServerEventBusService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// The websocket event bus subscribe behaviour: the subscribe frame both registers the dimension
// interest and answers the subscribing session with one snapshot frame carrying the dimension's
// current entities (the re-subscriber catch-up), while every other inbound frame stays ignored.
// The snapshot supplier is faked here — the real supplier's content is pinned on the engine
// service side (OcServerEntityEndpointTest).
class OcServerEventBusServiceTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    // A session whose handshake principal is the standard fixture player, open and accepting
    // messages.
    private WebSocketSession session(String id) {
        var session = mock(WebSocketSession.class);

        when(session.getAttributes()).thenReturn(Map.of(
                OcServerUserHandshakeInterceptor.OC_USER_ATTRIBUTE, OcServerTestSupport.PLAYER));
        when(session.isOpen()).thenReturn(true);
        when(session.getId()).thenReturn(id);

        return session;
    }

    private static OcServerEventBusService bus() {
        var player = new OcServerApiEntity();
        player.setId(7L);
        player.setTypeName("player");
        player.setHealth("10");
        player.setShield("0");

        return new OcServerEventBusService(MAPPER,
                dimensionId -> dimensionId == 1L
                        ? new OcServerEventBusService.OcServerDimensionSnapshot(7L, List.of(player))
                        : new OcServerEventBusService.OcServerDimensionSnapshot(0L, List.of()));
    }

    @Test
    @DisplayName("subscribe 帧触发一帧 snapshot：发给订阅 session，内容为该维度实体 DTO")
    void subscribeAnswersWithTheDimensionSnapshot() throws Exception {
        var session = session("s1");
        var bus = bus();

        bus.afterConnectionEstablished(session);
        bus.handleTextMessage(session, new TextMessage(
                "{\"event\":\"subscribe\",\"dimensionId\":1}"));

        var captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session, times(1)).sendMessage(captor.capture());

        var frame = MAPPER.readValue(captor.getValue().getPayload(), Map.class);
        assertEquals(OcServerEventBusService.SNAPSHOT_EVENT, frame.get("event"));
        assertEquals(1, ((Number) frame.get(OcServerEventBusService.DIMENSION_ID_FIELD)).intValue());
        assertEquals(7, ((Number) frame.get(OcServerEventBusService.TICK_FIELD)).intValue());

        var entities = assertInstanceOf(List.class, frame.get(OcServerEventBusService.ENTITIES_FIELD));
        assertEquals(1, entities.size());
        var entity = assertInstanceOf(Map.class, entities.get(0));
        assertEquals(7, ((Number) entity.get(OcServerApiEntity.ID_FIELD)).intValue());
        assertEquals("player", entity.get(OcServerApiEntity.TYPE_NAME_FIELD));

        // The interest set is registered before the snapshot answers, so the incremental frames
        // that follow route to this session like before.
        assertEquals(java.util.Set.of(1L), bus.getDimensionSubscriptions().get(session));
    }

    @Test
    @DisplayName("快照只发给订阅的那个 session，同用户其他 session 不收")
    void snapshotGoesOnlyToTheSubscribingSession() throws Exception {
        var subscriber = session("s1");
        var bystander = session("s2");
        var bus = bus();

        bus.afterConnectionEstablished(subscriber);
        bus.afterConnectionEstablished(bystander);
        bus.handleTextMessage(subscriber, new TextMessage(
                "{\"event\":\"subscribe\",\"dimensionId\":1}"));

        verify(subscriber, times(1)).sendMessage(any(TextMessage.class));
        verify(bystander, never()).sendMessage(any(TextMessage.class));
    }

    @Test
    @DisplayName("未知维度：supplier 抛出被吞掉，session 不被撕掉")
    void unknownDimensionSwallowsTheSupplierFailure() throws Exception {
        var session = session("s1");

        // The realistic failure is the engine service's unknown-dimension rejection; the bus
        // must log and answer nothing instead of letting the exception close the session.
        var bus = new OcServerEventBusService(MAPPER, dimensionId -> {
            throw OcServerCommandRejected.badRequest("unknown dimension " + dimensionId);
        });
        bus.afterConnectionEstablished(session);
        bus.handleTextMessage(session, new TextMessage(
                "{\"event\":\"subscribe\",\"dimensionId\":42}"));

        verify(session, never()).sendMessage(any(TextMessage.class));
        // The interest is registered either way.
        assertEquals(java.util.Set.of(42L), bus.getDimensionSubscriptions().get(session));
    }

    @Test
    @DisplayName("非 subscribe 帧与坏帧不发快照")
    void otherFramesTriggerNothing() throws Exception {
        var session = session("s1");
        var bus = bus();

        bus.afterConnectionEstablished(session);
        bus.handleTextMessage(session, new TextMessage("{\"event\":\"ping\"}"));
        bus.handleTextMessage(session, new TextMessage("not json at all"));
        bus.handleTextMessage(session, new TextMessage(
                "{\"event\":\"subscribe\",\"dimensionId\":\"not-a-number\"}"));

        verify(session, never()).sendMessage(any(TextMessage.class));
        assertTrue(bus.getDimensionSubscriptions().isEmpty());
    }

    // ---------- async push (the sender pool contract) ----------

    // The direct executor runs every deliver on the calling thread, so the push tests stay
    // deterministic; the skip test uses the real pool because it needs one send parked in
    // flight while later rounds run.
    private static ExecutorService directExecutor() {
        return new java.util.concurrent.AbstractExecutorService() {

            @Override
            public void execute(Runnable command) {
                command.run();
            }

            @Override
            public void shutdown() {
            }

            @Override
            public java.util.List<Runnable> shutdownNow() {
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

    private static Map<String, Object> frame(String marker) {
        return Map.of("event", "entity-update", "marker", marker);
    }

    // Polls until the supplier holds or the deadline passes (the sender pool acts on its own
    // thread; the assertions on its side effects need the same patience).
    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 2000L;

        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline)
                throw new AssertionError("condition not reached within 2s");

            Thread.sleep(10L);
        }
    }

    @Test
    @DisplayName("push 按维度兴趣投递：直连执行器下同步送达，未订阅维度不收")
    void pushRoutesByDimensionInterestThroughTheSenderPool() throws Exception {
        var subscriber = session("s1");
        var bystander = session("s2");
        var bus = bus();
        bus.setSendExecutor(directExecutor());

        bus.afterConnectionEstablished(subscriber);
        bus.afterConnectionEstablished(bystander);
        // Interest registered directly (the subscribe frame would also answer a snapshot, whose
        // sendMessage would pollute the frame counts below).
        bus.getDimensionSubscriptions().computeIfAbsent(subscriber,
                key -> java.util.concurrent.ConcurrentHashMap.newKeySet()).add(1L);

        // Dimension 2: only the unsubscribed bystander (empty interest = every dimension).
        bus.push(OcServerTestSupport.PLAYER, List.of(2L), frame("dim2"));
        var captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(bystander, times(1)).sendMessage(captor.capture());
        verify(subscriber, never()).sendMessage(any(TextMessage.class));
        assertEquals("dim2", MAPPER.readValue(captor.getValue().getPayload(), Map.class)
                .get("marker"));

        // Dimension 1: both receive.
        bus.push(OcServerTestSupport.PLAYER, List.of(1L), frame("dim1"));
        verify(subscriber, times(1)).sendMessage(any(TextMessage.class));
        verify(bystander, times(2)).sendMessage(any(TextMessage.class));
    }

    @Test
    @DisplayName("发送失败即断开：IOException 关闭并移除 session，后续 push 不再触达死链")
    void aFailedSendClosesAndRemovesTheSession() throws Exception {
        var session = session("s1");
        doThrow(new IOException("dead link")).when(session).sendMessage(any(TextMessage.class));
        var bus = bus();
        bus.setSendExecutor(directExecutor());

        bus.afterConnectionEstablished(session);
        bus.push(OcServerTestSupport.PLAYER, List.of(), frame("x"));

        verify(session).close(any(CloseStatus.class));
        assertTrue(bus.getSessions().isEmpty(), "the dead session left the user's table");

        // The next push must not queue behind the socket that will never drain.
        bus.push(OcServerTestSupport.PLAYER, List.of(), frame("y"));
        verify(session, times(1)).sendMessage(any(TextMessage.class));
    }

    @Test
    @DisplayName("慢客户端保护：会话队列满后跳帧，连续 60 轮跳帧后断开")
    void aWedgedSessionIsDisconnectedAfterTenSkippedRounds() throws Exception {
        var slow = session("slow");
        var entered = new CountDownLatch(1);
        var gate = new CountDownLatch(1);
        var firstSend = new AtomicBoolean(true);
        // Only the first send parks (it holds the session's drain); later frames fill the
        // per-session queue until it is full, then drop one per push.
        doAnswer(invocation -> {
            if (firstSend.compareAndSet(true, false)) {
                entered.countDown();
                gate.await(5L, TimeUnit.SECONDS);
            }
            return null;
        }).when(slow).sendMessage(any(TextMessage.class));

        var bus = bus();
        bus.afterConnectionEstablished(slow);

        // Wait for round 0 to park in the sender thread; the next SESSION_QUEUE_LIMIT pushes queue
        // behind it and the following SEND_SKIP_DISCONNECT_ROUNDS pushes drop; the last drop tears
        // the link down.
        bus.push(OcServerTestSupport.PLAYER, List.of(), frame("r0"));
        assertTrue(entered.await(2, TimeUnit.SECONDS), "the first send parked");
        int queued = OcServerEventBusService.SESSION_QUEUE_LIMIT;
        for (int round = 1; round <= queued + OcServerEventBusService.SEND_SKIP_DISCONNECT_ROUNDS; round++) {
            bus.push(OcServerTestSupport.PLAYER, List.of(), frame("r" + round));
        }

        verify(slow, timeout(2000L)).close(any(CloseStatus.class));
        await(() -> bus.getSessions().isEmpty());
        verify(slow, times(1)).sendMessage(any(TextMessage.class));

        gate.countDown();
    }

    @Test
    @DisplayName("同一会话同 tick 多帧按顺序全部送达：排队而不互相挤掉（entity-changed + bullets 不再丢帧）")
    void framesPushedWhileASendIsParkedQueueUpAndArriveInOrder() throws Exception {
        var session = session("s1");
        var firstEntered = new CountDownLatch(1);
        var gate = new CountDownLatch(1);
        var firstSend = new AtomicBoolean(true);
        var received = new CopyOnWriteArrayList<String>();
        doAnswer(invocation -> {
            received.add(((TextMessage) invocation.getArgument(0)).getPayload());

            if (firstSend.compareAndSet(true, false)) {
                firstEntered.countDown();
                gate.await(5L, TimeUnit.SECONDS);
            }
            return null;
        }).when(session).sendMessage(any(TextMessage.class));

        var bus = bus();
        bus.afterConnectionEstablished(session);
        try {
            bus.push(OcServerTestSupport.PLAYER, List.of(), frame("r0"));
            assertTrue(firstEntered.await(2, TimeUnit.SECONDS), "the first send parked");

            // Frames pushed while r0 is still on the wire queue behind it instead of being dropped.
            bus.push(OcServerTestSupport.PLAYER, List.of(), frame("r1"));
            bus.push(OcServerTestSupport.PLAYER, List.of(), frame("r2"));
            bus.push(OcServerTestSupport.PLAYER, List.of(), frame("r3"));
            gate.countDown();

            await(() -> received.size() == 4);
            var markers = new ArrayList<String>();

            for (var payload : received)
                markers.add(markerOf(payload));
            assertEquals(List.of("r0", "r1", "r2", "r3"), markers,
                    "every frame arrived, in push order");
            verify(session, never()).close(any(CloseStatus.class));
        } finally {
            gate.countDown();
        }
    }

    private static String markerOf(String payload) throws Exception {
        @SuppressWarnings("unchecked")
        var frame = (Map<String, Object>) MAPPER.readValue(payload, Map.class);
        return String.valueOf(frame.get("marker"));
    }

    @Test
    @DisplayName("发送队列满：丢帧并记日志，调用方（tick 线程）不被阻塞也不抛出")
    void aFullSendQueueDropsTheFrameInsteadOfThrowing() throws Exception {
        var session = session("s1");
        var rejecting = java.util.concurrent.Executors.newSingleThreadExecutor();
        rejecting.shutdown();
        var bus = bus();
        bus.setSendExecutor(rejecting);

        bus.afterConnectionEstablished(session);

        assertDoesNotThrow(() -> bus.push(OcServerTestSupport.PLAYER, List.of(), frame("x")));
        verify(session, never()).sendMessage(any(TextMessage.class));
        verify(session, never()).close(any(CloseStatus.class));
    }

}
