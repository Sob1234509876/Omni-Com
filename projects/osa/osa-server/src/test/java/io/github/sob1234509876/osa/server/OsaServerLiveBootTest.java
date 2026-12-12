package io.github.sob1234509876.osa.server;

import io.github.sob1234509876.osa.api.OsaApiJwtTokenFilter;
import io.github.sob1234509876.osa.api.OsaApiUser;
import io.github.sob1234509876.osa.api.OsaApiUserDao;
import io.github.sob1234509876.osa.server.security.filter.OsaServerJwtFilter;
import io.github.sob1234509876.osa.server.service.OsaServerUtilityService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.security.web.SecurityFilterChain;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

// The standalone server for real, gated like the launcher's live test: boots Main on a free port
// against the live infrastructure (a MongoDB on localhost:27017 for the user round trip and an
// FTP server on localhost:21 the FtpTemplate connects to at boot), so CI must not run it:
//   OC_LIVE_INFRA=true gradlew :projects:osa:osa-server:test --tests '*OsaServerLiveBootTest'
// Pins the half of the family's merge contract that lives in this server: standalone, OSA's own
// JWT filter and chain are the registered pair and they serve the private surface, with the
// bearer header and with ?token= alike. The registration alone is OsaServerSecurityAssemblyTest.
@EnabledIfEnvironmentVariable(named = "OC_LIVE_INFRA", matches = "true")
class OsaServerLiveBootTest {

    private static final String PASSWORD = "osa-live-boot-test";
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Test
    @DisplayName("standalone boot: OSA's own filter and chain serve, with the header and with ?token=")
    void standaloneBootServesWithItsOwnFilterAndChain() throws Exception {
        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(Main.class)
                .properties("server.port=0")
                .run()) {
            var port = ((ServletWebServerApplicationContext) context).getWebServer()
                    .getPort();
            var base = "http://localhost:" + port;

            // Exactly one JWT filter and one chain, and they are OSA's own: the back-off of the
            // other servers never touches a context that holds OSA alone.
            assertEquals(1, context.getBeanNamesForType(OsaApiJwtTokenFilter.class).length);
            assertEquals(1, context.getBeanNamesForType(SecurityFilterChain.class).length);
            assertInstanceOf(OsaServerJwtFilter.class, context.getBean(OsaApiJwtTokenFilter.class));

            var user = temporaryUser(context);

            try {
                var http = HttpClient.newBuilder()
                        .version(HttpClient.Version.HTTP_1_1)
                        .build();

                assertEquals(200, get(http, base + "/.well-known/jwks.json", null).statusCode(), "JWKS");
                assertEquals(403, get(http, base + "/private/osa/whoami", null).statusCode(), "anonymous");

                var token = login(http, base, user);

                // The private handlers resolve the caller by the principal's username-as-id: a
                // 200 proves the filter authenticated the unified lightweight principal.
                assertEquals(200, get(http, base + "/private/osa/whoami", token).statusCode(), "bearer header");
                assertEquals(200, get(http, base + "/private/osa/whoami?token=" + token, null).statusCode(), "?token=");
            } finally {
                context.getBean(OsaApiUserDao.class).deleteById(user.getId());
            }
        }
    }

    // A throwaway account for the token round trip, created through the context's own services
    // the way a registration would, and removed again afterwards.
    private static OsaApiUser temporaryUser(ConfigurableApplicationContext context) {
        var user = new OsaApiUser();

        user.setUsername("osa-live-boot-test");
        user.setPassword(PASSWORD);
        context.getBean(OsaServerUtilityService.class).initializeSafeUser(user);
        return context.getBean(OsaApiUserDao.class).save(user);
    }

    private static String login(HttpClient http, String base, OsaApiUser user) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(base + "/anonymous/osa/login"))
                .timeout(TIMEOUT)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("id=" + user.getId() + "&password=" + PASSWORD))
                .build();
        var response = http.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode(), "login: " + response.body());
        return response.body();
    }

    private static HttpResponse<String> get(HttpClient http, String url, String token) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(url))
                .timeout(TIMEOUT)
                .GET();

        if (token != null)
            request.header("Authorization", "Bearer " + token);

        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

}
