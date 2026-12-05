package io.github.sob1234509876.osc.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.github.sob1234509876.osc.api.request.OscApiRequest;
import io.github.sob1234509876.osc.api.resource.OscApiFileResource;
import io.github.sob1234509876.osc.api.resource.OscApiMessage;
import io.github.sob1234509876.osc.api.social.OscApiChat;
import io.github.sob1234509876.osc.api.social.OscApiChatUser;
import io.github.sob1234509876.osc.api.social.OscApiRoom;
import io.github.sob1234509876.osc.api.social.OscApiRoomUser;
import io.github.sob1234509876.osc.client.api.OscLibraryProperty;
import io.github.sob1234509876.osc.client.exception.OscClientError;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.ToString;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.Nullable;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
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
import java.util.Objects;

/**
 * Default {@link OscOperations} implementation over spring-web {@link RestClient}, shaped like
 * the osftp-library {@code FtpTemplate}: constructor-injected transport plus property, the
 * operations interface is the contract, the configuration beans are the override points.
 *
 * <p>The HTTP template methods ({@link #requestText}, {@link #requestJson}, {@link
 * #requestJsonList}, {@link #requestEmpty}) mirror the web-client {@code client.ts} request
 * layer: paths get {@link OscLibraryProperty#getPathPrefix()} prepended, the OSA JWT is
 * attached as a Bearer header whenever {@link #setJwt(String)} provided one, error statuses
 * raise {@link OscClientError} from the {@code description} header (with the {@code /error}
 * JSON body's {@code error} field as fallback), and transport failures map to status 0.
 *
 * <p>All request bodies are form or multipart data (the server binds everything with
 * {@code @RequestParam}); responses are JSON deserialized into the osc-api DTOs.
 */
@Slf4j
@Getter
@ToString
@NoArgsConstructor
@RequiredArgsConstructor
public class OscTemplate implements OscOperations {

    public static final String DESCRIPTION_HEADER = "description";
    public static final String ERROR_FIELD = "error";

    public static final String CHAT_USER_ENDPOINT = "/public/chat-user";
    public static final String CHAT_ENDPOINT = "/public/chat";
    public static final String ROOM_ENDPOINT = "/public/room";
    public static final String ROOM_USER_ENDPOINT = "/public/room-user";
    public static final String ROOM_USERS_ENDPOINT = "/public/room-users";
    public static final String SEARCH_CHAT_USERS_ENDPOINT = "/public/search/chat-user";
    public static final String SEARCH_ROOMS_ENDPOINT = "/public/search/room";
    public static final String MESSAGE_ENDPOINT = "/public/message";
    public static final String RESOURCE_FILE_ENDPOINT = "/public/resource/file";
    public static final String UPLOAD_MESSAGE_ENDPOINT = "/private/upload-message";
    public static final String UPLOAD_FILE_ENDPOINT = "/private/upload-file";
    public static final String UPDATE_CHAT_USER_ENDPOINT = "/private/update-chat-user";
    public static final String CREATE_ROOM_ENDPOINT = "/private/room/create-room";
    public static final String DELETE_CHAT_ENDPOINT = "/private/chat/delete-chat";
    public static final String DELETE_ROOM_ENDPOINT = "/private/room/delete-room";
    public static final String UPDATE_ROOM_ENDPOINT = "/private/room/update-room";
    public static final String CHECK_IN_ENDPOINT = "/private/room/check-in";
    public static final String UPDATE_ROOM_USER_ENDPOINT = "/private/room/update-user";
    public static final String REMOVE_ROOM_USER_ENDPOINT = "/private/room/remove-user";
    public static final String MUTE_ENDPOINT = "/private/room/mute";
    public static final String GIVE_NICKNAME_ENDPOINT = "/private/room/give-nickname";
    public static final String REQUEST_ENDPOINT = "/private/request";
    public static final String REQUESTS_ENDPOINT = "/private/request/requests";
    public static final String ACCEPT_REQUEST_ENDPOINT = "/private/request/accept-request";
    public static final String REJECT_REQUEST_ENDPOINT = "/private/request/reject-request";
    public static final String REQUEST_BE_FRIENDS_ENDPOINT = "/private/request/operation/request-be-friends";
    public static final String REQUEST_JOIN_ROOM_ENDPOINT = "/private/request/operation/request-join-room";
    public static final String FRIENDS_ENDPOINT = "/private/friends";
    public static final String CHATS_ENDPOINT = "/private/chats";
    public static final String ROOMS_ENDPOINT = "/private/rooms";

    @NonNull
    private RestClient client;

    @NonNull
    private OscLibraryProperty config;

    @ToString.Exclude
    private String jwt;

    @NonNull
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    {
        log.info("Constructed {}", this);
    }

    @Override
    public void afterPropertiesSet() {
        log.info("OscTemplate targeting {} (path prefix '{}')", config.getBaseUri(), config.getPathPrefix());
    }

    @Override
    public void destroy() {
        // Nothing to release: REST calls are stateless and the event bus owns its WebSocket.
    }

    @Override
    public void setJwt(@Nullable String jwt) {
        this.jwt = jwt;
    }

    // ------------------------------------------------------------------
    // Public reads
    // ------------------------------------------------------------------

    @NonNull
    @Override
    public OscApiChatUser getChatUser(long id) {
        return requestJson(HttpMethod.GET, CHAT_USER_ENDPOINT, params("id", id), null, null, OscApiChatUser.class);
    }

    @NonNull
    @Override
    public OscApiChat getChat(long id) {
        return requestJson(HttpMethod.GET, CHAT_ENDPOINT, params("id", id), null, null, OscApiChat.class);
    }

    @NonNull
    @Override
    public OscApiRoom getRoom(long id) {
        return requestJson(HttpMethod.GET, ROOM_ENDPOINT, params("id", id), null, null, OscApiRoom.class);
    }

    @NonNull
    @Override
    public OscApiRoomUser getRoomUser(long roomId, long userId) {
        return requestJson(HttpMethod.GET, ROOM_USER_ENDPOINT, params("roomId", roomId, "userId", userId), null, null, OscApiRoomUser.class);
    }

    @NonNull
    @Override
    public List<@NonNull OscApiRoomUser> getRoomUsers(long roomId) {
        return requestJsonList(HttpMethod.GET, ROOM_USERS_ENDPOINT, params("roomId", roomId), null, null, OscApiRoomUser.class);
    }

    @NonNull
    @Override
    public List<@NonNull OscApiChatUser> searchChatUsers(@NonNull String username) {
        return requestJsonList(HttpMethod.GET, SEARCH_CHAT_USERS_ENDPOINT, params("username", username), null, null, OscApiChatUser.class);
    }

    @NonNull
    @Override
    public List<@NonNull OscApiRoom> searchRooms(@NonNull String name) {
        return requestJsonList(HttpMethod.GET, SEARCH_ROOMS_ENDPOINT, params("name", name), null, null, OscApiRoom.class);
    }

    @NonNull
    @Override
    public List<@NonNull OscApiMessage> getMessages(@Nullable Long chatId, @Nullable Long roomId, @Nullable Long before, @Nullable Long limit) {
        return requestJsonList(HttpMethod.GET, MESSAGE_ENDPOINT, params("chatId", chatId, "roomId", roomId, "before", before, "limit", limit), null, null, OscApiMessage.class);
    }

    @Override
    public byte[] getResourceFile(long id) {
        var data = exchange(HttpMethod.GET, RESOURCE_FILE_ENDPOINT, params("id", id), null, null, byte[].class);
        return data == null ? new byte[0] : data;
    }

    // ------------------------------------------------------------------
    // Private writes
    // ------------------------------------------------------------------

    @NonNull
    @Override
    public OscApiMessage uploadMessage(@Nullable Long userId, @Nullable Long chatId, @Nullable Long roomId, @NonNull String type, @Nullable String content, @Nullable Long fileId) {
        var form = params("userId", userId, "chatId", chatId, "roomId", roomId, "type", type, "content", content, "fileId", fileId);
        return requestJson(HttpMethod.POST, UPLOAD_MESSAGE_ENDPOINT, null, form, null, OscApiMessage.class);
    }

    @NonNull
    @Override
    public OscApiFileResource uploadFile(@NonNull String name, @NonNull String contentType, byte @NonNull [] data) {
        // ByteArrayResource without a name would send no filename; the server derives the
        // resource name and content type from the multipart part headers.
        var resource = new ByteArrayResource(data) {
            @Override
            public String getFilename() {
                return name;
            }
        };
        var partHeaders = new HttpHeaders();
        partHeaders.setContentType(MediaType.parseMediaType(contentType));

        var parts = new LinkedMultiValueMap<String, Object>();
        parts.add("file", new HttpEntity<>(resource, partHeaders));

        return requestJson(HttpMethod.POST, UPLOAD_FILE_ENDPOINT, null, parts, MediaType.MULTIPART_FORM_DATA, OscApiFileResource.class);
    }

    @NonNull
    @Override
    public OscApiChatUser updateChatUser(@Nullable String bio) {
        return requestJson(HttpMethod.POST, UPDATE_CHAT_USER_ENDPOINT, null, params("bio", bio), null, OscApiChatUser.class);
    }

    @NonNull
    @Override
    public OscApiRoom createRoom(@NonNull String name, @Nullable String info) {
        return requestJson(HttpMethod.POST, CREATE_ROOM_ENDPOINT, null, params("name", name, "info", info), null, OscApiRoom.class);
    }

    @NonNull
    @Override
    public OscApiRoom updateRoom(long roomId, @Nullable String name, @Nullable String info) {
        return requestJson(HttpMethod.POST, UPDATE_ROOM_ENDPOINT, null, params("roomId", roomId, "name", name, "info", info), null, OscApiRoom.class);
    }

    @NonNull
    @Override
    public OscApiRoomUser updateRoomUser(long roomId, long userId, @Nullable String title, @Nullable Boolean admin) {
        var form = params("roomId", roomId, "userId", userId, "title", title, "admin", admin);
        return requestJson(HttpMethod.POST, UPDATE_ROOM_USER_ENDPOINT, null, form, null, OscApiRoomUser.class);
    }

    @NonNull
    @Override
    public OscApiRoomUser checkIn(long roomId) {
        return requestJson(HttpMethod.POST, CHECK_IN_ENDPOINT, null, params("roomId", roomId), null, OscApiRoomUser.class);
    }

    @NonNull
    @Override
    public OscApiRoomUser mute(long roomId, long userId, long minutes) {
        var form = params("roomId", roomId, "userId", userId, "minutes", minutes);
        return requestJson(HttpMethod.POST, MUTE_ENDPOINT, null, form, null, OscApiRoomUser.class);
    }

    @NonNull
    @Override
    public OscApiRoomUser giveNickname(long roomId, long userId, @NonNull String title) {
        var form = params("roomId", roomId, "userId", userId, "title", title);
        return requestJson(HttpMethod.POST, GIVE_NICKNAME_ENDPOINT, null, form, null, OscApiRoomUser.class);
    }

    @NonNull
    @Override
    public OscApiChat deleteChat(long chatId) {
        // DELETE parameters travel in the query string -- Tomcat does not parse a DELETE body.
        return requestJson(HttpMethod.DELETE, DELETE_CHAT_ENDPOINT, params("chatId", chatId), null, null, OscApiChat.class);
    }

    @NonNull
    @Override
    public OscApiRoom deleteRoom(long roomId) {
        return requestJson(HttpMethod.DELETE, DELETE_ROOM_ENDPOINT, params("roomId", roomId), null, null, OscApiRoom.class);
    }

    @NonNull
    @Override
    public OscApiRoomUser removeUser(long roomId, long userId) {
        return requestJson(HttpMethod.DELETE, REMOVE_ROOM_USER_ENDPOINT, params("roomId", roomId, "userId", userId), null, null, OscApiRoomUser.class);
    }

    @NonNull
    @Override
    public OscApiRequest getRequest(long requestId) {
        return requestJson(HttpMethod.GET, REQUEST_ENDPOINT, params("requestId", requestId), null, null, OscApiRequest.class);
    }

    @Override
    public long[] getRequests() {
        return requestJson(HttpMethod.GET, REQUESTS_ENDPOINT, null, null, null, long[].class);
    }

    @NonNull
    @Override
    public OscApiRequest requestBeFriends(long userId) {
        return requestJson(HttpMethod.POST, REQUEST_BE_FRIENDS_ENDPOINT, null, params("userId", userId), null, OscApiRequest.class);
    }

    @NonNull
    @Override
    public OscApiRequest requestJoinRoom(long roomId) {
        return requestJson(HttpMethod.POST, REQUEST_JOIN_ROOM_ENDPOINT, null, params("roomId", roomId), null, OscApiRequest.class);
    }

    @NonNull
    @Override
    public OscApiRequest acceptRequest(long requestId) {
        return requestJson(HttpMethod.POST, ACCEPT_REQUEST_ENDPOINT, null, params("requestId", requestId), null, OscApiRequest.class);
    }

    @NonNull
    @Override
    public OscApiRequest rejectRequest(long requestId) {
        return requestJson(HttpMethod.POST, REJECT_REQUEST_ENDPOINT, null, params("requestId", requestId), null, OscApiRequest.class);
    }

    @Override
    public long[] getFriends() {
        return requestJson(HttpMethod.GET, FRIENDS_ENDPOINT, null, null, null, long[].class);
    }

    @Override
    public long[] getChats() {
        return requestJson(HttpMethod.GET, CHATS_ENDPOINT, null, null, null, long[].class);
    }

    @Override
    public long[] getRooms() {
        return requestJson(HttpMethod.GET, ROOMS_ENDPOINT, null, null, null, long[].class);
    }

    // ------------------------------------------------------------------
    // HTTP template methods
    // ------------------------------------------------------------------

    /** Performs the request and returns the raw body text; {@code null} when the body is empty. */
    @Nullable
    protected String requestText(@NonNull HttpMethod method, @NonNull String endpoint,
                                 @Nullable MultiValueMap<String, String> query,
                                 @Nullable MultiValueMap<String, ?> body,
                                 @Nullable MediaType contentType) {
        return exchange(method, endpoint, query, body, contentType, String.class);
    }

    /** Performs the request, ignoring any body. */
    protected void requestEmpty(@NonNull HttpMethod method, @NonNull String endpoint,
                                @Nullable MultiValueMap<String, String> query,
                                @Nullable MultiValueMap<String, ?> body,
                                @Nullable MediaType contentType) {
        requestText(method, endpoint, query, body, contentType);
    }

    /**
     * Performs the request and deserializes the JSON body into {@code type}. Every osc endpoint
     * behind this helper answers with a JSON document ({@code ResponseEntity<Void>} endpoints go
     * through {@link #requestEmpty}), so an empty 2xx body is a protocol violation and we fail
     * fast instead of handing a lying null to the {@code @NonNull} operations above.
     */
    @NonNull
    protected <T> T requestJson(@NonNull HttpMethod method, @NonNull String endpoint,
                                @Nullable MultiValueMap<String, String> query,
                                @Nullable MultiValueMap<String, ?> body,
                                @Nullable MediaType contentType,
                                @NonNull Class<T> type) {
        return Objects.requireNonNull(parseJson(requestText(method, endpoint, query, body, contentType), type),
                endpoint + " response body was empty");
    }

    /** Performs the request and deserializes the JSON body into a list of {@code elementType}. */
    @NonNull
    protected <T> List<@NonNull T> requestJsonList(@NonNull HttpMethod method, @NonNull String endpoint,
                                                   @Nullable MultiValueMap<String, String> query,
                                                   @Nullable MultiValueMap<String, ?> body,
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
                           @Nullable MultiValueMap<String, ?> body,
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
            // Transport failure (connection refused, timeouts) -- the web-client maps these to
            // status 0 with the underlying message as description.
            throw new OscClientError(0, e.getMessage());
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

    @NonNull
    private OscClientError errorOf(@NonNull ClientHttpResponse response) {
        var status = 0;
        String description = null;
        try {
            status = response.getStatusCode().value();
            description = response.getHeaders().getFirst(DESCRIPTION_HEADER);
            if (!StringUtils.hasText(description))
                description = fallbackDescription(response.getBody());
        } catch (@NonNull IOException e) {
            log.warn("Failed to read the OSC error response", e);
        }
        return new OscClientError(status, description);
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
