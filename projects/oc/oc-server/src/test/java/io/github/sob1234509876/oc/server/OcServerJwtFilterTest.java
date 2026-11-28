package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.server.api.player.OcApiPlayer;
import io.github.sob1234509876.oc.server.security.filter.OcServerJwtFilter;
import io.github.sob1234509876.oc.server.service.OcServerOsaJwksService;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The JWT filter logic without a network: a mock JWKS service hands out the public key of a locally
 * generated RSA pair, and the token paths (missing, broken, valid) are checked against the security
 * context and the lazy player creation.
 */
class OcServerJwtFilterTest {

    private static final String KID = "test-kid";

    private final KeyPair keyPair = rsaKeyPair();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("无 token 直接放行且不建认证上下文")
    void missingTokenPassesUnauthenticated() throws Exception {
        var filter = filter();

        var chain = passThrough(filter, new MockHttpServletRequest("GET", "/public/world/bootstrap"));

        assertTrue(chain.getRequest() != null);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    @DisplayName("坏 token 放行交授权层处理")
    void brokenTokenPassesUnauthenticated() throws Exception {
        var filter = filter();

        var request = new MockHttpServletRequest("GET", "/private/player");
        request.addHeader("Authorization", "Bearer not-a-jwt");
        var chain = passThrough(filter, request);

        assertTrue(chain.getRequest() != null);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    @DisplayName("好 token（Bearer 与 ?token= 两条路径）建立认证并懒创建玩家")
    void validTokenCreatesPlayer() throws Exception {
        var filter = filter();
        var token = token();

        var headerRequest = new MockHttpServletRequest("GET", "/private/player");
        headerRequest.addHeader("Authorization", "Bearer " + token);
        var headerChain = passThrough(filter, headerRequest);

        var principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();

        assertTrue(principal instanceof OcApiPlayer);
        assertEquals(7L, ((OcApiPlayer) principal).getId());
        assertTrue(filter.getPlayerDao().existsById(7L));
        assertTrue(headerChain.getRequest() != null);

        SecurityContextHolder.clearContext();

        var queryRequest = new MockHttpServletRequest("GET", "/private/event-bus");
        queryRequest.setParameter("token", token);
        passThrough(filter, queryRequest);

        assertTrue(SecurityContextHolder.getContext().getAuthentication() != null);
    }

    @Test
    @DisplayName("过期 token 放行且不建认证")
    void expiredTokenPassesUnauthenticated() throws Exception {
        var filter = filter();
        var token = Jwts.builder()
                .header().keyId(KID).and()
                .subject("7")
                .expiration(new Date(System.currentTimeMillis() - 10_000L))
                .signWith(keyPair.getPrivate())
                .compact();

        var request = new MockHttpServletRequest("GET", "/private/player");
        request.addHeader("Authorization", "Bearer " + token);
        passThrough(filter, request);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    private OcServerJwtFilter filter() {
        var jwks = Mockito.mock(OcServerOsaJwksService.class);
        Mockito.when(jwks.getVerifyingKey(KID)).thenReturn(keyPair.getPublic());
        return new OcServerJwtFilter(jwks, new OcServerTestDaos.MapPlayerDao());
    }

    private String token() {
        return Jwts.builder()
                .header().keyId(KID).and()
                .subject("7")
                .expiration(new Date(System.currentTimeMillis() + 60_000L))
                .signWith(keyPair.getPrivate())
                .compact();
    }

    private MockFilterChain passThrough(OcServerJwtFilter filter, MockHttpServletRequest request) throws Exception {
        var response = new MockHttpServletResponse();
        var chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        return chain;
    }

    private static KeyPair rsaKeyPair() {
        try {
            var generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

}
