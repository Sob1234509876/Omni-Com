package io.github.sob1234509876.oc.server.configuration;

import io.github.sob1234509876.oc.server.security.OcServerUserHandshakeInterceptor;
import io.github.sob1234509876.oc.server.service.OcServerEventBusService;
import lombok.Data;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Slf4j
@Data
@RequiredArgsConstructor
@EnableWebSocket
@Configuration
@Import(OcServerServiceConfiguration.class)
public class OcServerWebSocketConfiguration implements WebSocketConfigurer {

    public static final String EVENT_BUS_PATH = "/private/event-bus";

    @NonNull
    private OcServerEventBusService ocServerEventBusService;

    @Bean
    @NonNull
    public OcServerUserHandshakeInterceptor ocServerUserHandshakeInterceptor() {
        return new OcServerUserHandshakeInterceptor();
    }

    @Override
    public void registerWebSocketHandlers(@NonNull WebSocketHandlerRegistry registry) {
        registry.addHandler(ocServerEventBusService, EVENT_BUS_PATH)
                .addInterceptors(ocServerUserHandshakeInterceptor())
                .setAllowedOrigins("*");
    }

}
