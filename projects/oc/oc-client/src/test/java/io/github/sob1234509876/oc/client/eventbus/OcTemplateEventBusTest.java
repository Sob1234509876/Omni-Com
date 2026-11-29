package io.github.sob1234509876.oc.client.eventbus;

import io.github.sob1234509876.oc.client.component.OcLibraryPropertyComponent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Event bus dispatcher, subscribe-frame and reconnect checks without any network: frames are
 * pushed through the package-visible {@code dispatch}, connection drops through
 * {@code onConnectionClosed}, and the transport itself is stubbed by {@code openConnection} /
 * {@code sendText} overrides.
 */
@SuppressWarnings("BusyWait")
class OcTemplateEventBusTest {

    @Test
    void dispatchDeliversEntityUpdateFrameAndUnsubscribeIsIdempotent() {
        var bus = new OcTemplateEventBus(new OcLibraryPropertyComponent());
        var received = new ArrayList<Map<String, Object>>();
        var calls = new AtomicInteger();
        var first = bus.subscribe(OcTemplateEventBus.EVENT_ENTITY_UPDATE, received::add);
        var second = bus.subscribe(OcTemplateEventBus.EVENT_ENTITY_UPDATE, payload -> calls.incrementAndGet());

        bus.dispatch("""
                {"event":"entity-update","tick":42,"changes":[
                  {"id":7,"typeName":"carrier","kind":"set","dimensionId":1,"x":2.5,"y":3.5,"rotation":0.0,"health":"100","shield":"0"}]}
                """);

        assertEquals(1, received.size());
        assertEquals(42, ((Number) received.get(0).get("tick")).intValue());
        assertEquals(1, ((List<?>) received.get(0).get("changes")).size());
        assertEquals(1, calls.get());

        first.close();
        assertTrue(first.isClosed());
        first.close();
        bus.dispatch("{\"event\":\"entity-update\",\"tick\":43,\"changes\":[]}");

        assertEquals(1, received.size());
        assertEquals(2, calls.get());
    }

    @Test
    void dispatchRoutesByEventFieldAndIgnoresUnknownOrMalformedFrames() {
        var bus = new OcTemplateEventBus(new OcLibraryPropertyComponent());
        var chunks = new ArrayList<Map<String, Object>>();
        var instructions = new ArrayList<Map<String, Object>>();
        var entityUpdates = new AtomicInteger();
        bus.subscribe(OcTemplateEventBus.EVENT_CHUNK, chunks::add);
        bus.subscribe(OcTemplateEventBus.EVENT_INSTRUCTION_UPDATE, instructions::add);
        bus.subscribe(OcTemplateEventBus.EVENT_ENTITY_UPDATE, payload -> entityUpdates.incrementAndGet());

        bus.dispatch("{\"event\":\"chunk\",\"dimensionId\":1,\"x\":2,\"y\":3}");
        bus.dispatch("{\"event\":\"instruction-update\",\"name\":\"resupply\",\"state\":\"registered\"}");
        bus.dispatch("not json");
        bus.dispatch("{}");
        bus.dispatch("{\"dimensionId\":1}");
        bus.dispatch("{\"event\":\"chunk-removed\"}");

        assertEquals(1, chunks.size());
        assertEquals(1L, ((Number) chunks.get(0).get("dimensionId")).longValue());
        assertEquals(2L, ((Number) chunks.get(0).get("x")).longValue());
        assertEquals(3L, ((Number) chunks.get(0).get("y")).longValue());
        assertEquals(1, instructions.size());
        assertEquals("registered", instructions.get(0).get("state"));
        assertEquals(0, entityUpdates.get());
    }

    @Test
    void subscribeDimensionSendsInboundFrameAndResendReDeclaresInterestAfterReconnect() {
        var bus = new CapturingEventBus(configWithDelay(50));
        bus.connect("jwt");

        bus.subscribe(3);
        assertEquals("{\"event\":\"subscribe\",\"dimensionId\":3}", bus.sent.get(0));

        bus.subscribe(5);
        assertEquals("{\"event\":\"subscribe\",\"dimensionId\":5}", bus.sent.get(1));

        // The server drops the interest set together with the session, so every (re)connect
        // re-sends one frame per stored dimension.
        bus.resendSubscriptions();
        assertEquals(4, bus.sent.size());
        assertEquals("{\"event\":\"subscribe\",\"dimensionId\":3}", bus.sent.get(2));
        assertEquals("{\"event\":\"subscribe\",\"dimensionId\":5}", bus.sent.get(3));
    }

    @Test
    void connectionCloseSchedulesReconnectAfterConfiguredDelay() {
        var bus = new CountingEventBus(configWithDelay(50));
        bus.connect("jwt");

        assertEquals(1, bus.opens.get());

        bus.onConnectionClosed();
        awaitEquals(2, bus.opens);
    }

    @Test
    void manualDisconnectSuppressesReconnect() {
        var bus = new CountingEventBus(configWithDelay(50));
        bus.connect("jwt");

        assertEquals(1, bus.opens.get());
        bus.disconnect();
        bus.onConnectionClosed();
        awaitEquals(1, bus.opens);
    }

    private static OcLibraryPropertyComponent configWithDelay(int reconnectDelay) {
        var config = new OcLibraryPropertyComponent();
        config.setReconnectDelay(reconnectDelay);
        return config;
    }

    private static void awaitEquals(int expected, AtomicInteger actual) {
        var deadline = System.currentTimeMillis() + 2000;
        while (actual.get() != expected && System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        assertEquals(expected, actual.get());
    }

    private static final class CountingEventBus extends OcTemplateEventBus {

        private final AtomicInteger opens = new AtomicInteger();

        private CountingEventBus(OcLibraryPropertyComponent config) {
            super(config);
        }

        @Override
        protected void openConnection() {
            opens.incrementAndGet();
        }

    }

    private static final class CapturingEventBus extends OcTemplateEventBus {

        private final List<String> sent = new ArrayList<>();

        private CapturingEventBus(OcLibraryPropertyComponent config) {
            super(config);
        }

        @Override
        protected void openConnection() {
            // Stubbed: no transport, so the frames are captured below without a session.
        }

        @Override
        protected void sendText(String json) {
            sent.add(json);
        }

    }

}
