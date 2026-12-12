package io.github.sob1234509876.osa.server.security.filter;

import io.github.sob1234509876.osa.api.OsaApiJwtTokenFilter;
import io.github.sob1234509876.osa.api.OsaApiUser;
import io.github.sob1234509876.osa.server.component.OsaServerPropertyComponent;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Date;
import java.util.List;

// Verifies the OSA-signed token with the local key: OSA is the issuer, so it never needs the JWKS
// endpoint. In the single-process launch (oc-plugin-test's OcPluginDevServer) it is the one JWT
// filter of the merged context and authenticates the OC and OSC faces as well, which is why it
// keeps the two conventions their own filters were built on: the token may travel as ?token= (a
// websocket handshake cannot carry an Authorization header), and the principal is the unified
// lightweight identity, never the stored record.
@EqualsAndHashCode(callSuper = true)
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OsaServerJwtFilter extends OncePerRequestFilter implements OsaApiJwtTokenFilter {

    public static final String AUTHENTICATION_HEADER = "Authorization";
    public static final String BEARER_PREFIX = "Bearer ";
    public static final String TOKEN_QUERY_PARAMETER = "token";

    @NonNull
    private OsaServerPropertyComponent osaServerPropertyComponent;

    @NonNull
    private UserDetailsService userDetailsService;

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
                    .verifyWith(osaServerPropertyComponent.getJwtVerifyingKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

        } catch (@NonNull Throwable t) {
            filterChain.doFilter(request, response);
            return;
        }

        var exp = claims.getExpiration();

        if (exp == null || exp.before(new Date())) {
            filterChain.doFilter(request, response);
            return;
        }

        var username = claims.getSubject();

        if (username == null) {
            filterChain.doFilter(request, response);
            return;
        }

        UserDetails userDetails;
        try {
            userDetails = userDetailsService.loadUserByUsername(username);
        } catch (@NonNull Throwable t) {
            filterChain.doFilter(request, response);
            return;
        }

        // The stored record is consulted, not exposed: it proves the user still exists and lends
        // its authorities to the /admin/** rule. The principal itself is the lightweight identity
        // (id and username both the OSA user id string) that every private handler of the family
        // resolves the caller through - OC and OSC parse the username as the id - so the record's
        // own username must never surface here.
        OsaApiUser principal;
        try {
            principal = new OsaApiUser(List.copyOf(userDetails.getAuthorities()), "", username);
            principal.setId(Long.parseLong(username));
        } catch (@NonNull NumberFormatException e) {
            filterChain.doFilter(request, response);
            return;
        }

        var authToken = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

        SecurityContextHolder.getContext()
                .setAuthentication(authToken);

        filterChain.doFilter(request, response);
    }

}
