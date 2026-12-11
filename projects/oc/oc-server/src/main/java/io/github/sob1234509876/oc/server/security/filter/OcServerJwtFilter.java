package io.github.sob1234509876.oc.server.security.filter;

import io.github.sob1234509876.oc.server.api.player.OcApiPlayer;
import io.github.sob1234509876.oc.server.api.player.OcApiPlayerDao;
import io.github.sob1234509876.oc.server.service.OcServerOsaJwksService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Date;
import java.util.List;

// Verifies the OSA-signed bearer token (header or ?token= query parameter, the latter keeps the
// websocket handshake simple) and resolves the player the token belongs to. The subject claim
// carries the OSA user id; a player seeing the id for the first time is lazily created and saved,
// so the rest of the server can treat OcApiPlayer as always present for authenticated requests.
@Slf4j
@EqualsAndHashCode(callSuper = true)
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerJwtFilter extends OncePerRequestFilter {

    public static final String AUTHENTICATION_HEADER = "Authorization";
    public static final String BEARER_PREFIX = "Bearer ";
    public static final String TOKEN_QUERY_PARAMETER = "token";

    // The single-process merged deployment: OSA's /private/osa/whoami looks its user up by this
    // request attribute (the two-form principal fallback channel; the attribute name is a
    // duplicated literal on the OSA side - no cross-module dependency).
    public static final String SUBJECT_ATTRIBUTE = "osa.jwt.subject";

    @NonNull
    private OcServerOsaJwksService osaJwksService;

    @NonNull
    private OcApiPlayerDao playerDao;

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        return "OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response, @NonNull FilterChain filterChain) throws ServletException, IOException {

        if (SecurityContextHolder.getContext()
                .getAuthentication() != null) {
            filterChain.doFilter(request, response);
            return;
        }

        var auth = request.getHeader(AUTHENTICATION_HEADER);

        String token;

        if (auth != null && auth.startsWith(BEARER_PREFIX))
            token = auth.substring(BEARER_PREFIX.length());
        else
            token = request.getParameter(TOKEN_QUERY_PARAMETER);

        if (token == null || token.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }

        Claims claims;
        try {
            claims = Jwts.parser()
                    .keyLocator(header -> {
                        var kid = (String) header.get("kid");

                        if (kid == null)
                            throw new RuntimeException("JWT header has no kid");

                        return osaJwksService.getVerifyingKey(kid);
                    })
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

        } catch (@NonNull Throwable t) {
            log.warn("OSA token verification failed", t);
            filterChain.doFilter(request, response);
            return;
        }

        var exp = claims.getExpiration();

        if (exp == null || exp.before(new Date())) {
            filterChain.doFilter(request, response);
            return;
        }

        var subject = claims.getSubject();

        if (subject == null) {
            filterChain.doFilter(request, response);
            return;
        }

        // The single-process merged deployment: OSA's /private/osa/whoami looks its user up by
        // this request attribute (the two-form principal fallback channel).
        request.setAttribute(SUBJECT_ATTRIBUTE, subject);

        OcApiPlayer player;
        try {
            var id = Long.parseLong(subject);
            var res = playerDao.findById(id);

            if (res.isEmpty()) {
                var newPlayer = new OcApiPlayer();

                newPlayer.setId(id);
                newPlayer.setJoinTime(System.currentTimeMillis());
                player = playerDao.save(newPlayer);
            } else
                player = res.get();

        } catch (@NonNull Throwable t) {
            log.warn("OC player resolution failed", t);
            filterChain.doFilter(request, response);
            return;
        }

        var authToken = new UsernamePasswordAuthenticationToken(player, null, List.of());
        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

        SecurityContextHolder.getContext()
                .setAuthentication(authToken);

        filterChain.doFilter(request, response);
    }

}
