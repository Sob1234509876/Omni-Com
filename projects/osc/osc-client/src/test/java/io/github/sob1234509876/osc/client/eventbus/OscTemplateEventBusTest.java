package io.github.sob1234509876.osc.client.eventbus;

import io.github.sob1234509876.osc.client.component.OscLibraryPropertyComponent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Event bus dispatcher and reconnect checks without any network: frames are pushed through the
 * package-visible {@code dispatch}, connection drops through {@code onConnectionClosed}, and
 * the transport itself is stubbed by an {@code openConnection} override.
 */
@SuppressWarnings("BusyWait")
class OscTemplateEventBusTest {

    @Test
    void dispatchDeliversFramesAndUnsubscribeStopsDelivery() {
        var bus = new OscTemplateEventBus(new OscLibraryPropertyComponent());
        var received = new ArrayList<Map<String, Object>>();
        var calls = new AtomicInteger();
        var first = bus.subscribe(OscTemplateEventBus.EVENT_MESSAGE, received::add);
        var second = bus.subscribe(OscTemplateEventBus.EVENT_MESSAGE, payload -> calls.incrementAndGet());

        bus.dispatch("{\"event\":\"message\",\"chatId\":3,\"message\":{\"id\":9}}");

        assertEquals(1, received.size());
        assertEquals(3, ((Number) received.get(0).get("chatId")).intValue());
        assertEquals(1, calls.get());

        first.close();
        assertTrue(first.isClosed());
        first.close();
        bus.dispatch("{\"event\":\"message\",\"chatId\":4}");

        assertEquals(1, received.size());
        assertEquals(2, calls.get());
    }

    @Test
    void malformedAndUnknownFramesAreIgnored() {
        var bus = new OscTemplateEventBus(new OscLibraryPropertyComponent());
        var calls = new AtomicInteger();
        bus.subscribe(OscTemplateEventBus.EVENT_ROOM_DELETE, payload -> calls.incrementAndGet());

        bus.dispatch("not json");
        bus.dispatch("{}");
        bus.dispatch("{\"chatId\":1}");
        bus.dispatch("{\"event\":\"room-update\"}");

        assertEquals(0, calls.get());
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

    private static OscLibraryPropertyComponent configWithDelay(int reconnectDelay) {
        var config = new OscLibraryPropertyComponent();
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

    private static final class CountingEventBus extends OscTemplateEventBus {

        private final AtomicInteger opens = new AtomicInteger();

        private CountingEventBus(OscLibraryPropertyComponent config) {
            super(config);
        }

        @Override
        protected void openConnection() {
            opens.incrementAndGet();
        }

    }

}
