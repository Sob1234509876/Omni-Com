package io.github.sob1234509876.osc.server.service;

import io.github.sob1234509876.osc.api.social.OscApiChat;
import io.github.sob1234509876.osc.api.social.OscApiChatDao;
import io.github.sob1234509876.osc.api.social.OscApiChatUser;
import io.github.sob1234509876.osc.api.resource.OscApiMessageDao;
import io.github.sob1234509876.osc.api.social.OscApiRoom;
import io.github.sob1234509876.osc.api.social.OscApiRoomDao;
import io.github.sob1234509876.osc.api.social.OscApiRoomUser;
import io.github.sob1234509876.osc.api.social.OscApiRoomUserDao;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.http.ResponseEntity;

import java.util.LinkedHashMap;

@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OscServerDeleteService {

    @NonNull
    private OscApiChatDao chatDao;

    @NonNull
    private OscApiRoomDao roomDao;

    @NonNull
    private OscApiRoomUserDao roomUserDao;

    @NonNull
    private OscApiMessageDao messageDao;

    @NonNull
    private OscServerEventBusService oscServerEventBusService;

    public ResponseEntity<@Nullable OscApiChat> deleteChat(@NonNull OscApiChatUser me, long chatId) {
        var chatRes = chatDao.findById(chatId);

        if (chatRes.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "Chat not found")
                    .build();

        var chat = chatRes.get();

        if (chat.getUserAId() != me.getId() && chat.getUserBId() != me.getId())
            return ResponseEntity.status(403)
                    .header("description", "Not a chat participant")
                    .build();

        var other = chat.getUserAId() == me.getId() ? chat.getUserBId() : chat.getUserAId();

        messageDao.deleteByChatId(chat.getId());
        chatDao.delete(chat);

        var event = new LinkedHashMap<String, Object>();

        event.put("event", "chat-delete");
        event.put("chatId", chat.getId());
        oscServerEventBusService.push(other, event);

        return ResponseEntity.ok(chat);
    }

    public ResponseEntity<@Nullable OscApiRoom> deleteRoom(@NonNull OscApiChatUser me, long roomId) {
        var roomRes = roomDao.findById(roomId);

        if (roomRes.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "Room not found")
                    .build();

        var room = roomRes.get();

        if (room.getOwnerId() != me.getId())
            return ResponseEntity.status(403)
                    .header("description", "Only the room owner can delete the room")
                    .build();

        var event = new LinkedHashMap<String, Object>();

        event.put("event", "room-delete");
        event.put("roomId", room.getId());

        for (var member : roomUserDao.findByRoomId(room.getId()))
            oscServerEventBusService.push(member.getUserId(), event);

        messageDao.deleteByRoomId(room.getId());
        roomUserDao.deleteByRoomId(room.getId());
        roomDao.delete(room);

        return ResponseEntity.ok(room);
    }

    public ResponseEntity<@Nullable OscApiRoomUser> removeUser(@NonNull OscApiChatUser me, long roomId, long userId) {
        var roomRes = roomDao.findById(roomId);

        if (roomRes.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "Room not found")
                    .build();

        var room = roomRes.get();

        if (userId == room.getOwnerId())
            return ResponseEntity.status(403)
                    .header("description", "The room owner cannot be removed")
                    .build();

        var targetRes = roomUserDao.findByRoomIdAndUserId(room.getId(), userId);

        if (targetRes.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "Room user not found")
                    .build();

        var target = targetRes.get();

        if (userId != me.getId()) {
            var actorRes = roomUserDao.findByRoomIdAndUserId(room.getId(), me.getId());

            if (actorRes.isEmpty() || (!actorRes.get()
                    .isAdmin() && me.getId() != room.getOwnerId()))
                return ResponseEntity.status(403)
                        .header("description", "Only the room owner or admins can remove users")
                        .build();

            if (target.isAdmin() && me.getId() != room.getOwnerId())
                return ResponseEntity.status(403)
                        .header("description", "Only the room owner can remove admins")
                        .build();
        }

        roomUserDao.delete(target);

        var event = new LinkedHashMap<String, Object>();

        event.put("event", "room-remove");
        event.put("roomId", room.getId());
        event.put("roomUser", target);
        oscServerEventBusService.push(userId, event);

        for (var member : roomUserDao.findByRoomId(room.getId()))
            oscServerEventBusService.push(member.getUserId(), event);

        return ResponseEntity.ok(target);
    }

}
