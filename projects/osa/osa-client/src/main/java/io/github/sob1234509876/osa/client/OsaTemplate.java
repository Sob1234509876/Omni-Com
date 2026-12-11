package io.github.sob1234509876.osa.client;

import io.github.sob1234509876.osa.api.OsaApiUser;
import io.github.sob1234509876.osa.client.api.OsaLibraryProperty;
import io.github.sob1234509876.osa.client.exception.OsaClientError;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.ToString;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.Nullable;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Stateful like {@code FtpTemplate}, but the state is a bearer token instead of an FTP
 * session: {@link #login} stores the plain-text JWT and every /private request attaches
 * it as {@code Authorization: Bearer} automatically; anonymous and public endpoints
 * never leak it. The HTTP template layer below is the Java port of web-client
 * {@code src/plugins/osa/api/client.ts}: no JSON bodies anywhere (form/multipart only),
 * and the error contract is status code + {@code description} response header with a
 * two-step fallback.
 *
 * <p>Failures reach the caller as {@link OsaClientError} (server contract) or as a
 * plain {@link RuntimeException} (network/wiring failures, the FtpTemplate wrapping
 * convention); calling a /private endpoint without a token is a programming error and
 * throws {@link IllegalStateException} unwrapped.
 */
@Slf4j
@Getter
@ToString
@NoArgsConstructor
@RequiredArgsConstructor
public class OsaTemplate implements OsaOperations {

    // Paths mirror web-client src/plugins/osa/api/endpoints.ts one to one (1.1a contract).
    private static final String REGISTER_EMAIL = "/anonymous/osa/register/email";
    private static final String REGISTER = "/anonymous/osa/register";
    private static final String LOGIN = "/anonymous/osa/login";
    private static final String PUBLIC_PROFILE = "/public/osa/profile";
    private static final String PUBLIC_AVATAR = "/public/osa/avatar";
    private static final String USER_SEARCH = "/public/osa/user/search";
    private static final String JWKS = "/.well-known/jwks.json";
    private static final String WHOAMI = "/private/osa/whoami";
    private static final String PROFILE_UPDATE = "/private/osa/profile/update";
    private static final String AVATAR_UPLOAD = "/private/osa/avatar/upload";
    private static final String AVATAR_UPDATE = "/private/osa/avatar/update";
    private static final String PROFILE_DELETE = "/private/osa/profile/delete";
    private static final String AVATAR_DELETE = "/private/osa/avatar/delete";

    // The server sanitizes user JSON to authorities: [] (see web-client types.ts), which
    // is exactly the shape plain Jackson can map back into List<GrantedAuthority>.
    private static final ParameterizedTypeReference<List<OsaApiUser>> USER_LIST = new ParameterizedTypeReference<>() {
    };

    // Best-effort extraction of the "error" field from Spring's default /error JSON
    // ({"timestamp":..,"status":..,"error":..,"path":..}); kept regex-based because this
    // library ships no JSON mapper of its own, and unescaped quotes never occur in the
    // reason phrases the server puts there.
    private static final Pattern ERROR_FIELD = Pattern.compile("\"error\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");

    @NonNull
    private RestClient client;

    @NonNull
    private OsaLibraryProperty config;

    // Never let the token surface through toString()/logs.
    @ToString.Exclude
    private String jwt;

    {
        log.info("Constructed {}", this);
    }

    // ---------- anonymous ----------

    @SneakyThrows
    @Override
    public void registerEmail(@NonNull String email) {
        try {
            requestEmpty(client.post().uri(url(REGISTER_EMAIL)).body(form("email", email)));
        } catch (@NonNull Throwable t) {
            throw asRuntime(t);
        }
    }

    @SneakyThrows
    @Override
    public long register(@NonNull String email, @NonNull String code, @NonNull String username, @NonNull String password) {
        try {
            // authorities is required by the server binding but overwritten by it, so it
            // always travels as an empty string (same contract as the web client).
            var body = form("email", email, "code", code, "username", username, "password", password, "authorities", "");
            return requestJson(client.post().uri(url(REGISTER)).body(body), Long.class);
        } catch (@NonNull Throwable t) {
            throw asRuntime(t);
        }
    }

    @SneakyThrows
    @Override
    public @NonNull String login(long id, @NonNull String password) {
        try {
            var token = requestText(client.post().uri(url(LOGIN)).body(form("id", String.valueOf(id), "password", password)));
            this.jwt = token;
            return token;
        } catch (@NonNull Throwable t) {
            throw asRuntime(t);
        }
    }

    // ---------- public ----------

    @SneakyThrows
    @Override
    public @NonNull OsaApiUser getProfile(long id) {
        try {
            return requestJson(client.get().uri(url(PUBLIC_PROFILE, "id", String.valueOf(id))), OsaApiUser.class);
        } catch (@NonNull Throwable t) {
            throw asRuntime(t);
        }
    }

    @SneakyThrows
    @Override
    public byte @NonNull [] getAvatar(long id) {
        try {
            // ResponseEntity#getBody is @Nullable by its own contract; the avatar endpoint must
            // always carry the PNG bytes, so an absent body is a protocol violation: fail fast.
            return Objects.requireNonNull(request(client.get().uri(url(PUBLIC_AVATAR, "id", String.valueOf(id)))).getBody(),
                    "avatar response body was empty");
        } catch (@NonNull Throwable t) {
            throw asRuntime(t);
        }
    }

    @SneakyThrows
    @Override
    public @NonNull List<@NonNull OsaApiUser> searchUsers(@NonNull String username) {
        try {
            return requestJson(client.get().uri(url(USER_SEARCH, "username", username)), USER_LIST);
        } catch (@NonNull Throwable t) {
            throw asRuntime(t);
        }
    }

    @SneakyThrows
    @Override
    public @NonNull String getJwks() {
        try {
            return requestText(client.get().uri(url(JWKS)));
        } catch (@NonNull Throwable t) {
            throw asRuntime(t);
        }
    }

    // ---------- private (JWT) ----------

    @SneakyThrows
    @Override
    public @NonNull OsaApiUser whoami() {
        // The token guard runs before the try block on purpose: a missing JWT is a
        // programming error and must surface as IllegalStateException, not get wrapped.
        var authorization = bearer();
        try {
            return requestJson(client.get().uri(url(WHOAMI)).header(HttpHeaders.AUTHORIZATION, authorization), OsaApiUser.class);
        } catch (@NonNull Throwable t) {
            throw asRuntime(t);
        }
    }

    @SneakyThrows
    @Override
    public void updateProfile(@NonNull String username) {
        var authorization = bearer();
        try {
            // body.username/body.authorities are always required by the binding; plain
            // mode never touches password/email (mirrors profile.ts).
            requestEmpty(client.post().uri(url(PROFILE_UPDATE))
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .body(form("body.username", username, "body.authorities", "")));
        } catch (@NonNull Throwable t) {
            throw asRuntime(t);
        }
    }

    @SneakyThrows
    @Override
    public void updateProfileSensitive(@NonNull String username, @Nullable String oldPassword, @Nullable String newPassword, @Nullable String email) {
        var authorization = bearer();
        try {
            // changeSensitiveField=true unlocks password/email changes: the old password
            // travels as the pair's top-level password field, the new one as body.password
            // (the OsaApiStringUserSecurePair binding of the update controller).
            var body = new LinkedMultiValueMap<String, String>();
            body.add("changeSensitiveField", "true");
            body.add("password", oldPassword == null ? "" : oldPassword);
            body.add("body.username", username);
            body.add("body.authorities", "");
            body.add("body.password", newPassword == null ? "" : newPassword);
            if (email != null && !email.isEmpty())
                body.add("body.email", email);
            requestEmpty(client.post().uri(url(PROFILE_UPDATE))
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .body(body));
        } catch (@NonNull Throwable t) {
            throw asRuntime(t);
        }
    }

    @SneakyThrows
    @Override
    public void uploadAvatar(byte @NonNull [] image) {
        var authorization = bearer();
        try {
            requestEmpty(client.post().uri(url(AVATAR_UPLOAD))
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .body(avatarForm(image)));
        } catch (@NonNull Throwable t) {
            throw asRuntime(t);
        }
    }

    @SneakyThrows
    @Override
    public void updateAvatar(byte @NonNull [] image) {
        var authorization = bearer();
        try {
            requestEmpty(client.post().uri(url(AVATAR_UPDATE))
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .body(avatarForm(image)));
        } catch (@NonNull Throwable t) {
            throw asRuntime(t);
        }
    }

    @SneakyThrows
    @Override
    public void deleteProfile(@NonNull String password) {
        var authorization = bearer();
        try {
            // DELETE carries the password as a query parameter: Tomcat only parses POST
            // bodies, form-on-DELETE is unreliable (same decision as web-client auth.ts).
            requestEmpty(client.delete().uri(url(PROFILE_DELETE, "password", password))
                    .header(HttpHeaders.AUTHORIZATION, authorization));
        } catch (@NonNull Throwable t) {
            throw asRuntime(t);
        }
    }

    @SneakyThrows
    @Override
    public void deleteAvatar() {
        var authorization = bearer();
        try {
            requestEmpty(client.delete().uri(url(AVATAR_DELETE))
                    .header(HttpHeaders.AUTHORIZATION, authorization));
        } catch (@NonNull Throwable t) {
            throw asRuntime(t);
        }
    }

    // ---------- JWT state ----------

    @Override
    public void setJwt(@Nullable String jwt) {
        this.jwt = jwt;
    }

    @Override
    public void clearJwt() {
        this.jwt = null;
    }

    // ---------- lifecycle ----------

    @Override
    public void afterPropertiesSet() {
        // Fail at wiring time instead of on the first request with a broken URL.
        if (config.getBaseUri() == null || config.getBaseUri().isBlank())
            throw new IllegalStateException("osa.client.base-uri must not be blank");
    }

    @Override
    public void destroy() {
        // Security hygiene: no token outlives the bean.
        clearJwt();
    }

    // ---------- HTTP template layer: the Java port of client.ts ----------

    /**
     * client.ts request(): executes the prepared request and enforces the shared error
     * contract (status + description header + fallbacks); the three methods below only
     * differ in how the 2xx body is consumed. Override to hook custom error handling.
     *
     * @param request the prepared RestClient request spec
     * @return the 2xx response as raw bytes with headers and status
     * @throws OsaClientError on any non-2xx response
     */
    protected ResponseEntity<byte[]> request(@NonNull RestClient.RequestHeadersSpec<?> request) {
        return request.exchange((req, response) -> {
            assertSuccessful(response);
            return new ResponseEntity<>(response.getBody().readAllBytes(), response.getHeaders(), response.getStatusCode());
        });
    }

    /**
     * client.ts requestText(): raw body as UTF-8 text (login's plain-text JWT,
     * jwks.json).
     *
     * @param request the prepared RestClient request spec
     * @return the 2xx body decoded as UTF-8 text
     * @throws OsaClientError on any non-2xx response
     */
    protected String requestText(@NonNull RestClient.RequestHeadersSpec<?> request) {
        // ResponseEntity#getBody is @Nullable by contract; a missing 2xx body here would NPE
        // inside the String constructor anyway, so fail fast with a clear message instead.
        return new String(Objects.requireNonNull(request(request).getBody(), "response body was empty"),
                StandardCharsets.UTF_8);
    }

    /**
     * client.ts requestJson(): 2xx body decoded through the RestClient message
     * converters, so Jackson is picked up whenever it is on the classpath.
     *
     * @param request the prepared RestClient request spec
     * @param type    target type handed to the JSON converter
     * @param <T>     decoded body type
     * @return the decoded 2xx body
     * @throws OsaClientError on any non-2xx response
     */
    protected <T> T requestJson(@NonNull RestClient.RequestHeadersSpec<?> request, @NonNull Class<T> type) {
        return request.exchange((req, response) -> {
            assertSuccessful(response);
            return response.bodyTo(type);
        });
    }

    /**
     * Same as {@link #requestJson(RestClient.RequestHeadersSpec, Class)} for generic
     * element types such as the user search list.
     *
     * @param request the prepared RestClient request spec
     * @param type    target type handed to the JSON converter
     * @param <T>     decoded body type
     * @return the decoded 2xx body
     * @throws OsaClientError on any non-2xx response
     */
    protected <T> T requestJson(@NonNull RestClient.RequestHeadersSpec<?> request, @NonNull ParameterizedTypeReference<T> type) {
        return request.exchange((req, response) -> {
            assertSuccessful(response);
            return response.bodyTo(type);
        });
    }

    /**
     * client.ts requestEmpty(): the 2xx status is the only payload
     * ({@code ResponseEntity<Void>} endpoints).
     *
     * @param request the prepared RestClient request spec
     * @throws OsaClientError on any non-2xx response
     */
    protected void requestEmpty(@NonNull RestClient.RequestHeadersSpec<?> request) {
        request(request);
    }

    private void assertSuccessful(@NonNull RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse response) throws IOException {
        var status = response.getStatusCode();
        if (!status.is2xxSuccessful())
            throw clientError(response, status);
    }

    // Error contract = status code + description response header; when the header is
    // missing, fall back to the "error" field of Spring's default /error JSON and finally
    // to the HTTP status phrase. client.ts stops at an empty description; the phrase is
    // the Java-side improvement so the error message is never blank.
    private OsaClientError clientError(@NonNull RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse response, @NonNull HttpStatusCode status) throws IOException {
        var description = response.getHeaders().getFirst("description");
        if (description == null || description.isEmpty())
            description = fallbackDescription(response.getBody());
        if (description == null || description.isEmpty())
            description = reasonPhrase(status);
        return new OsaClientError(status.value(), description);
    }

    // HttpStatusCode has no reason phrase of its own; the enum lookup covers every
    // standard code and unknown codes fall back to the bare number.
    private String reasonPhrase(@NonNull HttpStatusCode status) {
        try {
            return HttpStatus.valueOf(status.value()).getReasonPhrase();
        } catch (@NonNull IllegalArgumentException unknownCode) {
            return "HTTP " + status.value();
        }
    }

    // Mirrors client.ts fallbackDescription(): bodies that are not /error JSON (e.g. an
    // empty 403) simply yield "" so the caller moves on to the status phrase.
    private String fallbackDescription(@NonNull InputStream body) throws IOException {
        var matcher = ERROR_FIELD.matcher(new String(body.readAllBytes(), StandardCharsets.UTF_8));
        return matcher.find() ? matcher.group(1) : "";
    }

    // ---------- request assembly helpers ----------

    /**
     * Absolute URL assembly mirrors client.ts resolveUrl(): the template never relies
     * on the injected RestClient having a baseUrl configured.
     *
     * @param path  endpoint path, e.g. {@code /public/osa/profile}
     * @param query flat key/value sequence appended as query parameters, URL-encoded
     *              like URL.searchParams
     * @return the absolute request URI
     */
    protected URI url(@NonNull String path, @NonNull String... query) {
        var base = config.getBaseUri();
        if (base.endsWith("/") && path.startsWith("/"))
            base = base.substring(0, base.length() - 1);
        var url = new StringBuilder(base).append(path);
        for (var i = 0; i + 1 < query.length; i += 2)
            url.append(i == 0 ? '?' : '&')
                    .append(URLEncoder.encode(query[i], StandardCharsets.UTF_8))
                    .append('=')
                    .append(URLEncoder.encode(query[i + 1], StandardCharsets.UTF_8));
        return URI.create(url.toString());
    }

    private String bearer() {
        return "Bearer " + requireJwt();
    }

    private String requireJwt() {
        if (jwt == null || jwt.isEmpty())
            throw new IllegalStateException("Not logged in: call login() or setJwt() before using /private endpoints");
        return jwt;
    }

    private MultiValueMap<String, String> form(@NonNull String... pairs) {
        var form = new LinkedMultiValueMap<String, String>();
        for (var i = 0; i + 1 < pairs.length; i += 2)
            form.add(pairs[i], pairs[i + 1]);
        return form;
    }

    // The server binds @ModelAttribute("avatar") MultipartFile; a named resource keeps
    // the multipart part's filename populated.
    private MultiValueMap<String, Object> avatarForm(byte @NonNull [] image) {
        var parts = new LinkedMultiValueMap<String, Object>();
        parts.add("avatar", new ByteArrayResource(image) {
            @Override
            public String getFilename() {
                return "avatar.png";
            }
        });
        return parts;
    }

    // FtpTemplate wraps everything non-contractual in RuntimeException(t); OsaClientError
    // IS the contract and must survive to the caller unwrapped.
    private RuntimeException asRuntime(@NonNull Throwable t) {
        if (t instanceof OsaClientError error)
            return error;
        return new RuntimeException(t);
    }
}
