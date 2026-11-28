package io.github.sob1234509876.osc.client.api;

/**
 * Property contract of the OSC client: connection settings shared by {@code OscTemplate} and
 * the event bus. The defaults implemented here mirror osc-server 2.1a (event bus path) and the
 * web-client event-bus composable (reconnect delay); the configuration-properties default is
 * {@link io.github.sob1234509876.osc.client.component.OscLibraryPropertyComponent}.
 */
public interface OscLibraryProperty {

    /**
     * Base URI of the osc-server, e.g. {@code http://localhost:8081}. The scheme is switched
     * {@code http} to {@code ws} ({@code https} to {@code wss}) for the event bus connection.
     */
    String getBaseUri();

    /**
     * Path prepended to every endpoint path before the request is built, for reverse-proxy
     * deployments where the server sits behind a prefix (the web-client {@code /osc-api} Vite
     * proxy scenario). Defaults to the empty string, i.e. talk to the server directly.
     */
    default String getPathPrefix() {
        return "";
    }

    /**
     * WebSocket registration path of the osc-server event bus (see
     * {@code OscServerWebSocketConfiguration.EVENT_BUS_PATH}). Defaults to
     * {@code /private/event-bus}.
     */
    default String getEventBusPath() {
        return "/private/event-bus";
    }

    /**
     * Delay in milliseconds before the event bus reconnects (or retries a failed connection
     * open) after the connection dropped. Defaults to 3000, matching the web-client
     * {@code RECONNECT_DELAY_MS}.
     */
    default int getReconnectDelay() {
        return 3000;
    }

}
