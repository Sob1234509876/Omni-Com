package io.github.sob1234509876.oc.server.security.filter;

import io.github.sob1234509876.oc.server.service.OcServerOsaJwksService;
import io.github.sob1234509876.osa.api.OsaApiJwtTokenFilter;
import io.github.sob1234509876.osa.api.OsaApiUser;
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
// websocket handshake simple) and authenticates only: the principal is the lightweight OsaApiUser
// carrying just the OSA user id (username = the id string). The player-side extension (OcServerApiPlayer)
// is resolved from the database on demand by OcServerPlayerService, never built here.
// The marker interface puts it on equal footing with the OSA and OSC filters: a merged context
// keeps one of the three, and OC registers this one only while none is registered yet.
@Slf4j
@EqualsAndHashCode(callSuper = true)
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerJwtFilter extends OncePerRequestFilter implements OsaApiJwtTokenFilter {

    public static final String AUTHENTICATION_HEADER = "Authorization";
    public static final String BEARER_PREFIX = "Bearer ";
    public static final String TOKEN_QUERY_PARAMETER = "token";

    @NonNull
    private OcServerOsaJwksService osaJwksService;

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

        OsaApiUser principal;
        try {
            principal = new OsaApiUser(List.of(), "", subject);
            principal.setId(Long.parseLong(subject));
        } catch (@NonNull NumberFormatException e) {
            filterChain.doFilter(request, response);
            return;
        }

        var authToken = new UsernamePasswordAuthenticationToken(principal, null, List.of());
        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

        SecurityContextHolder.getContext()
                .setAuthentication(authToken);

        filterChain.doFilter(request, response);
    }

}
