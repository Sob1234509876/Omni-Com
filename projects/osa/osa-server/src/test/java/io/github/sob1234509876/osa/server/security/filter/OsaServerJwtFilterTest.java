package io.github.sob1234509876.osa.server.security.filter;

import io.github.sob1234509876.osa.api.OsaApiJwtTokenFilter;
import io.github.sob1234509876.osa.api.OsaApiUser;
import io.github.sob1234509876.osa.server.component.OsaServerPropertyComponent;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// The JWT filter logic without a network or a database: a locally generated Ed25519 pair stands
// in for the key pair file and the UserDetailsService is a Mockito mock handing back a stored
// record. Pins the two properties the single-process launch (oc-plugin-test's OcPluginDevServer)
// relies on when this filter authenticates the OC and OSC faces as well: the token is read from
// ?token= when the header is missing (the websocket handshake), and the principal is the unified
// lightweight OsaApiUser whose id and username both carry the OSA user id string, the shape the
// OC/OSC lazy-create services and handshake interceptors parse, never the stored record itself.
class OsaServerJwtFilterTest {

    private static final String KID = "test-kid";
    private static final String USER_ID = "42";

    private final KeyPair keyPair = ed25519KeyPair();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("the filter is the shared JWT filter type the merged context recognizes")
    void carriesTheSharedMarkerType() {
        assertInstanceOf(OsaApiJwtTokenFilter.class, filter(storedUserDetailsService()));
    }

    @Test
    @DisplayName("a bearer token authenticates the lightweight principal, not the stored record")
    void bearerTokenAuthenticatesLightweightPrincipal() throws Exception {
        var request = new MockHttpServletRequest("GET", "/private/osa/whoami");
        request.addHeader("Authorization", "Bearer " + validToken());
        passThrough(filter(storedUserDetailsService()), request);

        var principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();

        // The stored record has username "alice": the principal must resolve by id, the way
        // every private handler of the family looks the caller up.
        assertInstanceOf(OsaApiUser.class, principal);
        assertEquals(42L, ((OsaApiUser) principal).getId());
        assertEquals(USER_ID, ((OsaApiUser) principal).getUsername());
        assertEquals("", ((OsaApiUser) principal).getPassword());
        // The record is still consulted for the authorities, so /admin/** keeps its role rule.
        assertEquals(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")),
                ((OsaApiUser) principal).getAuthorities());
    }

    @Test
    @DisplayName("a ?token= query parameter authenticates the same principal (websocket handshake)")
    void queryParameterTokenAuthenticatesLightweightPrincipal() throws Exception {
        var request = new MockHttpServletRequest("GET", "/private/oc/event-bus");
        request.setParameter("token", validToken());
        passThrough(filter(storedUserDetailsService()), request);

        var principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();

        assertInstanceOf(OsaApiUser.class, principal);
        assertEquals(42L, ((OsaApiUser) principal).getId());
        assertEquals(USER_ID, ((OsaApiUser) principal).getUsername());
    }

    @Test
    @DisplayName("no token passes through unauthenticated")
    void missingTokenPassesUnauthenticated() throws Exception {
        var chain = passThrough(filter(storedUserDetailsService()),
                new MockHttpServletRequest("GET", "/private/osa/whoami"));

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertNotNull(chain.getRequest());
    }

    @Test
    @DisplayName("a broken or expired token passes through unauthenticated")
    void brokenAndExpiredTokensPassUnauthenticated() throws Exception {
        var filter = filter(storedUserDetailsService());

        var broken = new MockHttpServletRequest("GET", "/private/osa/whoami");
        broken.addHeader("Authorization", "Bearer not-a-jwt");
        passThrough(filter, broken);
        assertNull(SecurityContextHolder.getContext().getAuthentication());

        var expired = new MockHttpServletRequest("GET", "/private/osa/whoami");
        expired.addHeader("Authorization", "Bearer " + token(USER_ID, new Date(System.currentTimeMillis() - 10_000L)));
        passThrough(filter, expired);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    @DisplayName("a token whose user no longer exists passes through unauthenticated")
    void unknownUserPassesUnauthenticated() throws Exception {
        var unknown = mock(UserDetailsService.class);
        when(unknown.loadUserByUsername(USER_ID)).thenThrow(new RuntimeException("not found"));

        var request = new MockHttpServletRequest("GET", "/private/osa/whoami");
        request.addHeader("Authorization", "Bearer " + validToken());
        passThrough(filter(unknown), request);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    private OsaServerJwtFilter filter(UserDetailsService userDetailsService) {
        var properties = mock(OsaServerPropertyComponent.class);
        when(properties.getJwtVerifyingKey()).thenReturn(keyPair.getPublic());
        return new OsaServerJwtFilter(properties, userDetailsService);
    }

    // What DaoUserDetailsService hands back: the stored record, username "alice".
    private UserDetailsService storedUserDetailsService() {
        var stored = new OsaApiUser(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")), "bcrypt-hash", "alice");

        stored.setId(42L);

        var service = mock(UserDetailsService.class);
        when(service.loadUserByUsername(USER_ID)).thenReturn(stored);
        return service;
    }

    private String validToken() {
        return token(USER_ID, new Date(System.currentTimeMillis() + 60_000L));
    }

    private String token(String subject, Date expiration) {
        return Jwts.builder()
                .header().keyId(KID).and()
                .subject(subject)
                .expiration(expiration)
                .signWith(keyPair.getPrivate())
                .compact();
    }

    private MockFilterChain passThrough(OsaServerJwtFilter filter, MockHttpServletRequest request) throws Exception {
        var chain = new MockFilterChain();
        filter.doFilter(request, new MockHttpServletResponse(), chain);
        return chain;
    }

    private static KeyPair ed25519KeyPair() {
        try {
            return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

}
