package io.github.sob1234509876.oc.server.security;

import io.github.sob1234509876.osa.api.OsaApiUser;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

// The principal is the lightweight OsaApiUser (username = the OSA user id string); the websocket
// side only ever needs the player id, so it is parsed once here and carried as the ocUser
// attribute instead of a full OcServerApiPlayer.
public class OcServerUserHandshakeInterceptor implements HandshakeInterceptor {

    public static final String OC_USER_ATTRIBUTE = "ocUser";

    @Override
    public boolean beforeHandshake(@NonNull ServerHttpRequest request, @NonNull ServerHttpResponse response, @NonNull WebSocketHandler wsHandler, @NonNull Map<@NonNull String, @NonNull Object> attributes) {
        var auth = SecurityContextHolder.getContext()
                .getAuthentication();

        if (auth != null && auth.getPrincipal() instanceof OsaApiUser user)
            attributes.put(OC_USER_ATTRIBUTE, Long.parseLong(user.getUsername()));

        return true;
    }

    @Override
    public void afterHandshake(@NonNull ServerHttpRequest request, @NonNull ServerHttpResponse response, @NonNull WebSocketHandler wsHandler, @Nullable Exception exception) {
    }

}
