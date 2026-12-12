package io.github.sob1234509876.oc.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntity;
import io.github.sob1234509876.oc.server.security.OcServerUserHandshakeInterceptor;
import io.github.sob1234509876.oc.server.service.OcServerCommandRejected;
import io.github.sob1234509876.oc.server.service.OcServerEventBusService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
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

}
