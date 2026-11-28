package io.github.sob1234509876.osc.client;

import io.github.sob1234509876.osc.api.request.OscApiRequest;
import io.github.sob1234509876.osc.api.resource.OscApiFileResource;
import io.github.sob1234509876.osc.api.resource.OscApiMessage;
import io.github.sob1234509876.osc.api.social.OscApiChat;
import io.github.sob1234509876.osc.api.social.OscApiChatUser;
import io.github.sob1234509876.osc.api.social.OscApiRoom;
import io.github.sob1234509876.osc.api.social.OscApiRoomUser;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;

import java.util.List;

/**
 * The full OSC chat-server REST surface, endpoint-for-endpoint from the osc-server 2.1a
 * controllers and the web-client {@code endpoints.ts} map. The public reads need no token;
 * private operations are authenticated with the OSA-issued JWT (OSC never issues tokens --
 * inject it via {@link #setJwt(String)} and every request carries it as {@code Authorization:
 * Bearer ...}).
 *
 * <p>Error contract: any error status throws {@link io.github.sob1234509876.osc.client.exception.OscClientError}
 * with the server's {@code description} header; transport failures use status 0. Success
 * responses always carry the JSON body shown by the controllers.
 */
public interface OscOperations extends InitializingBean, DisposableBean {

    // ------------------------------------------------------------------
    // Public reads
    // ------------------------------------------------------------------

    @NonNull
    OscApiChatUser getChatUser(long id);

    @NonNull
    OscApiChat getChat(long id);

    @NonNull
    OscApiRoom getRoom(long id);

    @NonNull
    OscApiRoomUser getRoomUser(long roomId, long userId);

    @NonNull
    List<@NonNull OscApiRoomUser> getRoomUsers(long roomId);

    /** Chat users known to OSA by username (server caps the result at 50 entries). */
    @NonNull
    List<@NonNull OscApiChatUser> searchChatUsers(@NonNull String username);

    /** Rooms whose name contains the fragment (server caps the result at 50 entries). */
    @NonNull
    List<@NonNull OscApiRoom> searchRooms(@NonNull String name);

    /**
     * Message cursor page: exactly one of {@code chatId}/{@code roomId} must be given, results
     * arrive newest-first and {@code before} is a strict less-than cursor on the message id;
     * {@code limit} is positive and capped by the server page size (64 on stock settings).
     */
    @NonNull
    List<@NonNull OscApiMessage> getMessages(@Nullable Long chatId, @Nullable Long roomId, @Nullable Long before, @Nullable Long limit);

    /** Raw bytes of a previously uploaded file resource, served through the server's FTP store. */
    byte @NonNull [] getResourceFile(long id);

    // ------------------------------------------------------------------
    // Private writes (JWT required server-side)
    // ------------------------------------------------------------------

    /**
     * Send a message to a user (a chat is lazily created), an existing chat, or a room --
     * exactly one of {@code userId}/{@code chatId}/{@code roomId}. The {@code type} is an
     * {@link io.github.sob1234509876.osc.api.resource.OscApiMessageType} name; text messages
     * need {@code content}, non-text messages need {@code fileId}.
     */
    @NonNull
    OscApiMessage uploadMessage(@Nullable Long userId, @Nullable Long chatId, @Nullable Long roomId, @NonNull String type, @Nullable String content, @Nullable Long fileId);

    /** Upload file bytes as a named resource; the response carries the id for message {@code fileId}s. */
    @NonNull
    OscApiFileResource uploadFile(@NonNull String name, @NonNull String contentType, byte @NonNull [] data);

    @NonNull
    OscApiChatUser updateChatUser(@Nullable String bio);

    @NonNull
    OscApiRoom createRoom(@NonNull String name, @Nullable String info);

    @NonNull
    OscApiRoom updateRoom(long roomId, @Nullable String name, @Nullable String info);

    @NonNull
    OscApiRoomUser updateRoomUser(long roomId, long userId, @Nullable String title, @Nullable Boolean admin);

    @NonNull
    OscApiRoomUser checkIn(long roomId);

    @NonNull
    OscApiRoomUser mute(long roomId, long userId, long minutes);

    @NonNull
    OscApiRoomUser giveNickname(long roomId, long userId, @NonNull String title);

    @NonNull
    OscApiChat deleteChat(long chatId);

    @NonNull
    OscApiRoom deleteRoom(long roomId);

    @NonNull
    OscApiRoomUser removeUser(long roomId, long userId);

    @NonNull
    OscApiRequest getRequest(long requestId);

    /** Ids of the requests the signed-in user can see (sent, received, or targeting their rooms). */
    @NonNull
    long @NonNull [] getRequests();

    @NonNull
    OscApiRequest requestBeFriends(long userId);

    @NonNull
    OscApiRequest requestJoinRoom(long roomId);

    @NonNull
    OscApiRequest acceptRequest(long requestId);

    @NonNull
    OscApiRequest rejectRequest(long requestId);

    @NonNull
    long @NonNull [] getFriends();

    @NonNull
    long @NonNull [] getChats();

    @NonNull
    long @NonNull [] getRooms();

    /**
     * Inject the OSA-issued JWT (OSC authenticates with OSA tokens; it never issues its own).
     * Pass {@code null} or an empty string to clear it.
     */
    void setJwt(@Nullable String jwt);

}
