package io.github.sob1234509876.osa.client;

import io.github.sob1234509876.osa.api.OsaApiUser;
import io.github.sob1234509876.osa.client.exception.OsaClientError;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@DisplayName("OsaTemplate against a scripted mock server")
class OsaTemplateTest {

    private static final String BASE = "http://localhost:8080";

    // The sanitized user shape the server actually serializes: password is a single
    // space, authorities is always [] (see web-client types.ts) - which is also the only
    // shape plain Jackson can map back into GrantedAuthority.
    private static final String ALICE_JSON = """
            {"id":7,"accountNonExpired":true,"accountNonLocked":true,"credentialsNonExpired":true,
             "enabled":true,"authorities":[],"password":" ","username":"alice","email":"alice@example.com"}
            """;

    @Test
    @DisplayName("login posts the id/password form and stores the plain-text JWT")
    void loginStoresJwtFromPlainText() {
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/anonymous/osa/login"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().formData(form("id", "1", "password", "secret")))
                .andRespond(withSuccess("jwt-token", MediaType.TEXT_PLAIN));

        var template = mock.template();
        var token = template.login(1, "secret");

        assertEquals("jwt-token", token);
        assertEquals("jwt-token", template.getJwt());
        mock.server().verify();
    }

    @Test
    @DisplayName("register flow: request the email code, then post the user fields and read the new id")
    void registerFlowPostsEmailThenUserFields() {
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/anonymous/osa/register/email"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().formData(form("email", "alice@example.com")))
                .andRespond(withSuccess());
        mock.server().expect(requestTo(BASE + "/anonymous/osa/register"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().formData(form("email", "alice@example.com", "code", "123456",
                        "username", "alice", "password", "secret", "authorities", "")))
                .andRespond(withSuccess("42", MediaType.APPLICATION_JSON));

        var template = mock.template();
        template.registerEmail("alice@example.com");
        var id = template.register("alice@example.com", "123456", "alice", "secret");

        assertEquals(42, id);
        mock.server().verify();
    }

    @Test
    @DisplayName("whoami requires the token, sends it as Bearer and parses the sanitized user")
    void whoamiRequiresBearerAndParsesUser() {
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/private/osa/whoami"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer jwt-1"))
                .andRespond(withSuccess(ALICE_JSON, MediaType.APPLICATION_JSON));

        var template = mock.template();
        assertThrows(IllegalStateException.class, template::whoami);

        template.setJwt("jwt-1");
        var user = template.whoami();

        assertEquals(7, user.getId());
        assertEquals("alice", user.getUsername());
        assertEquals("alice@example.com", user.getEmail());
        assertTrue(user.isEnabled());
        assertTrue(user.getAuthorities().isEmpty());
        assertEquals("jwt-1", template.getJwt());

        template.clearJwt();
        assertNull(template.getJwt());
        assertThrows(IllegalStateException.class, template::whoami);
        mock.server().verify();
    }

    @Test
    @DisplayName("public profile fetches by id query and never leaks the stored token")
    void getProfileParsesPublicUserById() {
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/public/osa/profile?id=7"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(request -> assertFalse(request.getHeaders().containsKey(HttpHeaders.AUTHORIZATION),
                        "public endpoints must not carry a Bearer token (a valid one answers 403)"))
                .andRespond(withSuccess(ALICE_JSON, MediaType.APPLICATION_JSON));

        var template = mock.template();
        template.setJwt("jwt-2");
        var user = template.getProfile(7);

        assertEquals("alice", user.getUsername());
        assertTrue(user.isAccountNonExpired());
        assertTrue(user.isAccountNonLocked());
        assertTrue(user.isCredentialsNonExpired());
        assertTrue(user.getAuthorities().isEmpty());
        mock.server().verify();
    }

    @Test
    @DisplayName("user search decodes the query parameter and returns a typed list")
    void searchUsersParsesUserList() {
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/public/osa/user/search?username=ali"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        [{"id":7,"authorities":[],"password":" ","username":"alice","email":null},
                         {"id":8,"authorities":[],"password":" ","username":"albert","email":null}]
                        """, MediaType.APPLICATION_JSON));

        var template = mock.template();
        List<OsaApiUser> users = template.searchUsers("ali");

        assertEquals(2, users.size());
        assertEquals("alice", users.get(0).getUsername());
        assertNull(users.get(0).getEmail());
        assertEquals("albert", users.get(1).getUsername());
        mock.server().verify();
    }

    @Test
    @DisplayName("avatar download returns the raw image bytes untouched")
    void getAvatarReturnsRawBytes() {
        var mock = new MockServerRestClientBuilder();
        var png = new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x00, 0x01, 0x02};
        mock.server().expect(requestTo(BASE + "/public/osa/avatar?id=7"))
                .andRespond(withSuccess(png, MediaType.IMAGE_PNG));

        var template = mock.template();
        var image = template.getAvatar(7);

        assertArrayEquals(png, image);
        mock.server().verify();
    }

    @Test
    @DisplayName("profile update posts body.* fields; sensitive mode adds old/new password and email")
    void updateProfileSendsPlainAndSensitiveModes() {
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/private/osa/profile/update"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer jwt-3"))
                .andExpect(content().formData(form("body.username", "alice", "body.authorities", "")))
                .andRespond(withSuccess());
        mock.server().expect(requestTo(BASE + "/private/osa/profile/update"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer jwt-3"))
                .andExpect(content().formData(form("changeSensitiveField", "true",
                        "password", "old-pass", "body.username", "alice", "body.authorities", "",
                        "body.password", "new-pass", "body.email", "new@example.com")))
                .andRespond(withSuccess());

        var template = mock.template();
        template.setJwt("jwt-3");
        template.updateProfile("alice");
        template.updateProfileSensitive("alice", "old-pass", "new-pass", "new@example.com");

        mock.server().verify();
    }

    @Test
    @DisplayName("avatar upload travels as a multipart file part with the bearer token")
    void uploadAvatarSendsMultipartWithBearer() {
        var mock = new MockServerRestClientBuilder();
        var payload = new byte[] {1, 2, 3, 4, 5};
        mock.server().expect(requestTo(BASE + "/private/osa/avatar/upload"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer jwt-4"))
                .andExpect(request -> {
                    var contentType = request.getHeaders().getFirst(HttpHeaders.CONTENT_TYPE);
                    assertNotNull(contentType);
                    assertTrue(contentType.startsWith("multipart/form-data"), contentType);
                    // ISO-8859-1 makes the byte payload greppable without touching it.
                    var body = ((MockClientHttpRequest) request).getBodyAsBytes();
                    var text = new String(body, StandardCharsets.ISO_8859_1);
                    assertTrue(text.contains("name=\"avatar\""), text);
                    assertTrue(text.contains("filename=\"avatar.png\""), text);
                    assertTrue(text.contains(new String(payload, StandardCharsets.ISO_8859_1)), text);
                })
                .andRespond(withSuccess());

        var template = mock.template();
        template.setJwt("jwt-4");
        template.uploadAvatar(payload);

        mock.server().verify();
    }

    @Test
    @DisplayName("profile delete carries the password as query parameter plus bearer token")
    void deleteProfileSendsPasswordAsQuery() {
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/private/osa/profile/delete?password=old-pass"))
                .andExpect(method(HttpMethod.DELETE))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer jwt-5"))
                .andRespond(withSuccess());

        var template = mock.template();
        template.setJwt("jwt-5");
        template.deleteProfile("old-pass");

        mock.server().verify();
    }

    @Test
    @DisplayName("errors surface as OsaClientError: description header, then /error JSON, then the status phrase")
    void errorContractFallsBackFromHeaderToJsonToPhrase() {
        var descriptionHeaders = new HttpHeaders();
        descriptionHeaders.set("description", "User not found");
        var withHeader = new MockServerRestClientBuilder();
        withHeader.server().expect(requestTo(BASE + "/public/osa/profile?id=1"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).headers(descriptionHeaders));
        var error = assertThrows(OsaClientError.class, () -> withHeader.template().getProfile(1));
        assertEquals(404, error.getStatus());
        assertEquals("User not found", error.getDescription());
        assertEquals("User not found", error.getMessage());

        var withErrorJson = new MockServerRestClientBuilder();
        withErrorJson.server().expect(requestTo(BASE + "/private/osa/whoami"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN).body(
                        "{\"timestamp\":\"2026-01-01T00:00:00.000+00:00\",\"status\":403,\"error\":\"Forbidden\",\"path\":\"/private/osa/whoami\"}"));
        var jsonFallback = withErrorJson.template();
        jsonFallback.setJwt("jwt-6");
        var forbidden = assertThrows(OsaClientError.class, jsonFallback::whoami);
        assertEquals(403, forbidden.getStatus());
        assertEquals("Forbidden", forbidden.getDescription());

        var emptyBody = new MockServerRestClientBuilder();
        emptyBody.server().expect(requestTo(BASE + "/public/osa/avatar?id=2"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        var phrase = assertThrows(OsaClientError.class, () -> emptyBody.template().getAvatar(2));
        assertEquals(404, phrase.getStatus());
        assertEquals("Not Found", phrase.getDescription());

        withHeader.server().verify();
        withErrorJson.server().verify();
        emptyBody.server().verify();
    }

    private static MultiValueMap<String, String> form(String... pairs) {
        var form = new LinkedMultiValueMap<String, String>();
        for (var i = 0; i + 1 < pairs.length; i += 2)
            form.add(pairs[i], pairs[i + 1]);
        return form;
    }
}
