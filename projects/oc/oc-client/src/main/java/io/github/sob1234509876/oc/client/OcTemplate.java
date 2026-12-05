package io.github.sob1234509876.oc.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.client.api.OcLibraryProperty;
import io.github.sob1234509876.oc.client.exception.OcClientError;
import io.github.sob1234509876.oc.server.api.command.OcApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcApiCommandType;
import io.github.sob1234509876.oc.server.api.entity.OcApiEntity;
import io.github.sob1234509876.oc.server.api.instruction.OcApiInstruction;
import io.github.sob1234509876.oc.server.api.player.OcApiPlayer;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.ToString;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.Nullable;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Default {@link OcOperations} implementation over spring-web {@link RestClient}, shaped like
 * the sibling {@code OsaTemplate}/{@code OscTemplate}: constructor-injected transport plus
 * property, the operations interface is the contract, the configuration beans are the override
 * points.
 *
 * <p>The HTTP template methods ({@link #requestText}, {@link #requestJson}, {@link
 * #requestJsonList}, {@link #requestEmpty}) mirror the sibling request layer: paths get
 * {@link OcLibraryProperty#getPathPrefix()} prepended, the OSA JWT is attached as a Bearer
 * header whenever {@link #setJwt(String)} provided one (oc-server verifies the same token OSA
 * signed), error statuses raise {@link OcClientError} from the {@code description} header
 * (falling back to the {@code /error} JSON's {@code error} field and finally to the HTTP
 * status phrase), and transport failures map to status 0.
 *
 * <p>Every request is a GET with query parameters or a POST with a JSON body (the command posts
 * its {@link OcApiCommand} payload as one camelCase JSON document, Content-Type application/json);
 * responses are JSON deserialized into the oc-server-api DTOs, with the two composite payloads
 * carried by the client-side {@link OcWorldBootstrap} and {@link OcChunkView}.
 */
@SuppressWarnings("unchecked")
@Slf4j
@Getter
@ToString
@NoArgsConstructor
@RequiredArgsConstructor
public class OcTemplate implements OcOperations {

    public static final String DESCRIPTION_HEADER = "description";
    public static final String ERROR_FIELD = "error";

    public static final String BOOTSTRAP_ENDPOINT = "/public/world/bootstrap";
    public static final String CHUNK_ENDPOINT = "/public/chunk";
    public static final String ENTITIES_ENDPOINT = "/public/entities";
    public static final String PLAYER_ENDPOINT = "/private/player";
    public static final String INSTRUCTIONS_ENDPOINT = "/private/instructions";
    public static final String COMMAND_ENDPOINT = "/private/command";
    public static final String ORDERS_ENDPOINT = "/private/orders";

    @NonNull
    private RestClient client;

    @NonNull
    private OcLibraryProperty config;

    @ToString.Exclude
    private String jwt;

    // No JavaTimeModule on purpose, unlike the osc sibling: the oc contract carries every
    // timestamp as an epoch-millis long, so there is no Instant to read back.
    @NonNull
    private final ObjectMapper objectMapper = new ObjectMapper()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    {
        log.info("Constructed {}", this);
    }

    @Override
    public void afterPropertiesSet() {
        log.info("OcTemplate targeting {} (path prefix '{}')", config.getBaseUri(), config.getPathPrefix());
    }

    @Override
    public void destroy() {
        // Nothing to release: REST calls are stateless and the event bus owns its WebSocket.
    }

    // ------------------------------------------------------------------
    // JWT state
    // ------------------------------------------------------------------

    @Override
    public void setJwt(@Nullable String jwt) {
        this.jwt = jwt;
    }

    @Override
    public void clearJwt() {
        this.jwt = null;
    }

    // ------------------------------------------------------------------
    // Public reads
    // ------------------------------------------------------------------

    @NonNull
    @Override
    public OcWorldBootstrap getWorld() {
        // requestJson is @Nullable only for the empty-2xx-body case (the orders endpoint); the
        // bootstrap endpoint must always answer with a JSON document, so an empty body is a
        // protocol violation and we fail fast instead of returning a lying null.
        return Objects.requireNonNull(requestJson(HttpMethod.GET, BOOTSTRAP_ENDPOINT, null, null, null, OcWorldBootstrap.class),
                "bootstrap response body was empty");
    }

    @NonNull
    @Override
    public OcChunkView getChunk(long dimensionId, long x, long y) {
        // See getWorld: a chunk response without a JSON body is a protocol violation.
        return Objects.requireNonNull(requestJson(HttpMethod.GET, CHUNK_ENDPOINT, params("dimensionId", dimensionId, "x", x, "y", y), null, null, OcChunkView.class),
                "chunk response body was empty");
    }

    @NonNull
    @Override
    public List<@NonNull OcApiEntity> getEntities(long dimensionId, long x, long y) {
        return requestJsonList(HttpMethod.GET, ENTITIES_ENDPOINT, params("dimensionId", dimensionId, "x", x, "y", y), null, null, OcApiEntity.class);
    }

    // ------------------------------------------------------------------
    // Private surface (JWT required server-side)
    // ------------------------------------------------------------------

    @NonNull
    @Override
    public OcApiCommand submitCommand(@NonNull OcApiCommandType type, @Nullable Long entityId, @Nullable Long componentId,
            @Nullable Long sourceInventoryId, @Nullable Long targetInventoryId, @Nullable String recipeName,
            @Nullable String amount, @Nullable Long dimensionId, @Nullable Double x, @Nullable Double y,
            @Nullable String instructionName, @Nullable String instructionMode, @Nullable List<String> itemTags,
            @Nullable String unitName, @Nullable String actionName,
            @Nullable Long rallyDimensionId, @Nullable Double rallyX, @Nullable Double rallyY,
            int loops, long intervalTicks) {
        // The parameter style stays, the encoding layer is JSON now: the payload slots travel as
        // one camelCase JSON body (Content-Type application/json) that the server binds straight
        // onto its OcApiCommand. id/playerId/createTime stay unset -- the server stamps them. The
        // type serializes as its kebab-case wire name via the @JsonValue on OcApiCommandType.
        var payload = new OcApiCommand();
        payload.setType(type);
        payload.setEntityId(entityId);
        payload.setComponentId(componentId);
        payload.setSourceInventoryId(sourceInventoryId);
        payload.setTargetInventoryId(targetInventoryId);
        payload.setRecipeName(recipeName);
        payload.setAmount(amount);
        payload.setDimensionId(dimensionId);
        payload.setX(x);
        payload.setY(y);
        payload.setInstructionName(instructionName);
        payload.setInstructionMode(instructionMode);
        payload.setItemTags(itemTags);
        payload.setUnitName(unitName);
        payload.setActionName(actionName);
        payload.setRallyDimensionId(rallyDimensionId);
        payload.setRallyX(rallyX);
        payload.setRallyY(rallyY);
        payload.setLoops(loops);
        payload.setIntervalTicks(intervalTicks);
        // See getWorld: the command endpoint must echo the created command, so an empty
        // response body is a protocol violation and we fail fast.
        return Objects.requireNonNull(requestJson(HttpMethod.POST, COMMAND_ENDPOINT, null, payload,
                MediaType.APPLICATION_JSON, OcApiCommand.class), "command response body was empty");
    }

    @NonNull
    @Override
    @SuppressWarnings("rawtypes")
    public Map<@NonNull String, @Nullable Object> getOrders(long entityId) {
        var raw = (Map<String, Object>) requestJson(HttpMethod.GET, ORDERS_ENDPOINT,
                params("entityId", entityId), null, null, (Class) Map.class);
        return raw != null ? raw : Map.of();
    }

    @NonNull
    @Override
    public OcApiPlayer getPlayer() {
        // See getWorld: the player endpoint must always answer with a JSON document.
        return Objects.requireNonNull(requestJson(HttpMethod.GET, PLAYER_ENDPOINT, null, null, null, OcApiPlayer.class),
                "player response body was empty");
    }

    @NonNull
    @Override
    public List<@NonNull OcApiInstruction> getInstructions() {
        return requestJsonList(HttpMethod.GET, INSTRUCTIONS_ENDPOINT, null, null, null, OcApiInstruction.class);
    }

    // ------------------------------------------------------------------
    // HTTP template methods
    // ------------------------------------------------------------------

    /** Performs the request and returns the raw body text; {@code null} when the body is empty. */
    @Nullable
    protected String requestText(@NonNull HttpMethod method, @NonNull String endpoint,
                                 @Nullable MultiValueMap<String, String> query,
                                 @Nullable Object body,
                                 @Nullable MediaType contentType) {
        return exchange(method, endpoint, query, body, contentType, String.class);
    }

    /** Performs the request, ignoring any body. */
    protected void requestEmpty(@NonNull HttpMethod method, @NonNull String endpoint,
                                @Nullable MultiValueMap<String, String> query,
                                @Nullable Object body,
                                @Nullable MediaType contentType) {
        requestText(method, endpoint, query, body, contentType);
    }

    /** Performs the request and deserializes the JSON body into {@code type} (null on empty body). */
    @Nullable
    protected <T> T requestJson(@NonNull HttpMethod method, @NonNull String endpoint,
                                @Nullable MultiValueMap<String, String> query,
                                @Nullable Object body,
                                @Nullable MediaType contentType,
                                @NonNull Class<T> type) {
        return parseJson(requestText(method, endpoint, query, body, contentType), type);
    }

    /** Performs the request and deserializes the JSON body into a list of {@code elementType}. */
    @NonNull
    protected <T> List<@NonNull T> requestJsonList(@NonNull HttpMethod method, @NonNull String endpoint,
                                                   @Nullable MultiValueMap<String, String> query,
                                                   @Nullable Object body,
                                                   @Nullable MediaType contentType,
                                                   @NonNull Class<T> elementType) {
        return parseJsonList(requestText(method, endpoint, query, body, contentType), elementType);
    }

    @Nullable
    protected <T> T parseJson(@Nullable String text, @NonNull Class<T> type) {
        if (text == null || text.isEmpty())
            return null;

        try {
            return objectMapper.readValue(text, type);
        } catch (@NonNull JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    @NonNull
    protected <T> List<@NonNull T> parseJsonList(@Nullable String text, @NonNull Class<T> elementType) {
        if (text == null || text.isEmpty())
            return List.of();

        try {
            JavaType listType = objectMapper.getTypeFactory().constructCollectionType(List.class, elementType);
            return objectMapper.readValue(text, listType);
        } catch (@NonNull JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * The shared request core: everything above funnels through here so the path prefix, the
     * Bearer token and the error contract behave identically for every endpoint and response
     * type (text, JSON, binary).
     */
    @Nullable
    private <T> T exchange(@NonNull HttpMethod method, @NonNull String endpoint,
                           @Nullable MultiValueMap<String, String> query,
                           @Nullable Object body,
                           @Nullable MediaType contentType,
                           @NonNull Class<T> responseType) {
        var spec = client.method(method)
                .uri(builder -> buildUri(builder, endpoint, query))
                .headers(headers -> {
                    if (StringUtils.hasText(jwt))
                        headers.setBearerAuth(jwt);
                });

        if (body != null) {
            spec.contentType(contentType == null ? MediaType.APPLICATION_FORM_URLENCODED : contentType);
            spec.body(body);
        }

        try {
            return spec.retrieve()
                    .onStatus(HttpStatusCode::isError, (request, response) -> { throw errorOf(response); })
                    .body(responseType);
        } catch (@NonNull ResourceAccessException e) {
            // Transport failure (connection refused, timeouts) -- the request layer maps these to
            // status 0 with the underlying message as description.
            throw new OcClientError(0, e.getMessage());
        }
    }

    @NonNull
    private URI buildUri(@NonNull UriBuilder builder, @NonNull String endpoint, @Nullable MultiValueMap<String, String> query) {
        builder.path(config.getPathPrefix() + endpoint);
        if (query != null)
            for (var entry : query.entrySet())
                for (var value : entry.getValue())
                    builder.queryParam(entry.getKey(), value);
        return builder.build();
    }

    /**
     * Error contract = status code + description response header; when the header is missing,
     * fall back to the {@code error} field of Spring's default {@code /error} JSON and finally
     * to the HTTP status phrase (the Java-side improvement so the message is never blank).
     */
    @NonNull
    private OcClientError errorOf(@NonNull ClientHttpResponse response) {
        var status = 0;
        String description = null;
        try {
            var httpStatus = response.getStatusCode();
            status = httpStatus.value();
            description = response.getHeaders().getFirst(DESCRIPTION_HEADER);
            if (!StringUtils.hasText(description))
                description = fallbackDescription(response.getBody());
            if (!StringUtils.hasText(description))
                description = reasonPhrase(httpStatus);
        } catch (@NonNull IOException e) {
            log.warn("Failed to read the OC error response", e);
        }
        return new OcClientError(status, description);
    }

    /** description header fallback: Spring {@code /error} JSON's {@code error} field. */
    @Nullable
    private String fallbackDescription(@Nullable InputStream body) {
        if (body == null)
            return null;

        try {
            var tree = objectMapper.readTree(body);
            if (tree != null && tree.has(ERROR_FIELD) && tree.get(ERROR_FIELD).isTextual())
                return tree.get(ERROR_FIELD).asText();
        } catch (@NonNull IOException ignored) {
            // Business errors ship an empty body -- the description stays the header's.
        }
        return null;
    }

    /** HttpStatusCode has no reason phrase of its own; unknown codes fall back to the bare number. */
    @NonNull
    private String reasonPhrase(@NonNull HttpStatusCode status) {
        try {
            return HttpStatus.valueOf(status.value()).getReasonPhrase();
        } catch (@NonNull IllegalArgumentException unknownCode) {
            return "HTTP " + status.value();
        }
    }

    /** Pair-style parameter builder that skips null values (optional server params). */
    @NonNull
    private static MultiValueMap<String, String> params(Object... pairs) {
        var map = new LinkedMultiValueMap<String, String>();
        for (var i = 0; i + 1 < pairs.length; i += 2) {
            var value = pairs[i + 1];
            if (value != null)
                map.add((String) pairs[i], String.valueOf(value));
        }
        return map;
    }

}
