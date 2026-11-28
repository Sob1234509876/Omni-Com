package io.github.sob1234509876.oc.server.security;

import io.github.sob1234509876.oc.server.api.player.OcApiPlayer;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.Nullable;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

@Slf4j
public class OcServerUserHandshakeInterceptor implements HandshakeInterceptor {

    public static final String OC_USER_ATTRIBUTE = "ocUser";

    @Override
    public boolean beforeHandshake(@NonNull ServerHttpRequest request, @NonNull ServerHttpResponse response, @NonNull WebSocketHandler wsHandler, @NonNull Map<@NonNull String, @NonNull Object> attributes) {
        var auth = SecurityContextHolder.getContext()
                .getAuthentication();

        if (auth != null && auth.getPrincipal() instanceof OcApiPlayer player)
            attributes.put(OC_USER_ATTRIBUTE, player);

        return true;
    }

    @Override
    public void afterHandshake(@NonNull ServerHttpRequest request, @NonNull ServerHttpResponse response, @NonNull WebSocketHandler wsHandler, @Nullable Exception exception) {
    }

}
