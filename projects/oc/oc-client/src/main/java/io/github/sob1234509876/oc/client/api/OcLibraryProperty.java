package io.github.sob1234509876.oc.client.api;

/**
 * Property contract of the OC client: connection settings shared by {@code OcTemplate} and the
 * event bus. The defaults implemented here mirror oc-server 1.0a (the stock server port and the
 * event bus path) and the game client's event-bus behaviour (reconnect delay); the
 * configuration-properties default is
 * {@link io.github.sob1234509876.oc.client.component.OcLibraryPropertyComponent}.
 */
public interface OcLibraryProperty {

    /**
     * Base URI of the oc-server, e.g. {@code http://localhost:8082}. The scheme is switched
     * {@code http} to {@code ws} ({@code https} to {@code wss}) for the event bus connection.
     */
    String getBaseUri();

    /**
     * Path prepended to every endpoint path before the request is built, for reverse-proxy
     * deployments where the server sits behind a prefix. Defaults to the empty string, i.e.
     * talk to the server directly.
     */
    default String getPathPrefix() {
        return "";
    }

    /**
     * WebSocket registration path of the oc-server event bus (see
     * {@code OcServerWebSocketConfiguration.EVENT_BUS_PATH}). Defaults to
     * {@code /private/event-bus}.
     */
    default String getEventBusPath() {
        return "/private/event-bus";
    }

    /**
     * Delay in milliseconds before the event bus reconnects (or retries a failed connection
     * open) after the connection dropped. Defaults to 3000, matching the game client's
     * reconnect behaviour.
     */
    default int getReconnectDelay() {
        return 3000;
    }

}
