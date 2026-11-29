package io.github.sob1234509876.osc.server.controller;

import io.github.sob1234509876.osc.api.social.OscApiChat;
import io.github.sob1234509876.osc.api.social.OscApiChatUser;
import io.github.sob1234509876.osc.api.resource.OscApiMessage;
import io.github.sob1234509876.osc.api.request.OscApiRequest;
import io.github.sob1234509876.osc.api.social.OscApiRoom;
import io.github.sob1234509876.osc.api.social.OscApiRoomUser;
import io.github.sob1234509876.osc.server.service.OscServerReadService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Data
@NoArgsConstructor
@RequiredArgsConstructor
@RestController
public class OscServerReadController {

    @NonNull
    private OscServerReadService oscServerReadService;

    @GetMapping("/public/chat-user")
    public ResponseEntity<@Nullable OscApiChatUser> getChatUser(@RequestParam("id") long id) {
        return oscServerReadService.getChatUser(id);
    }

    @GetMapping("/public/chat")
    public ResponseEntity<@Nullable OscApiChat> getChat(@RequestParam("id") long id) {
        return oscServerReadService.getChat(id);
    }

    @GetMapping("/public/room")
    public ResponseEntity<@Nullable OscApiRoom> getRoom(@RequestParam("id") long id) {
        return oscServerReadService.getRoom(id);
    }

    @GetMapping("/public/room-user")
    public ResponseEntity<@Nullable OscApiRoomUser> getRoomUser(@RequestParam("roomId") long roomId, @RequestParam("userId") long userId) {
        return oscServerReadService.getRoomUser(roomId, userId);
    }

    @GetMapping("/public/room-users")
    public ResponseEntity<@Nullable List<@NonNull OscApiRoomUser>> getRoomUsers(@RequestParam("roomId") long roomId) {
        return oscServerReadService.getRoomUsers(roomId);
    }

    @GetMapping("/public/search/chat-user")
    public ResponseEntity<@Nullable List<@NonNull OscApiChatUser>> searchChatUsers(@RequestParam("username") @NonNull String username) {
        return oscServerReadService.searchChatUsers(username);
    }

    @GetMapping("/public/search/room")
    public ResponseEntity<@NonNull List<@NonNull OscApiRoom>> searchRooms(@RequestParam("name") @NonNull String name) {
        return oscServerReadService.searchRooms(name);
    }

    @GetMapping("/public/message")
    public ResponseEntity<@Nullable List<OscApiMessage>> getMessages(@RequestParam(value = "chatId", required = false) Long chatId,
                                                           @RequestParam(value = "roomId", required = false) Long roomId,
                                                           @RequestParam(value = "before", required = false) Long before,
                                                           @RequestParam(value = "limit", required = false) Long limit) {
        return oscServerReadService.getMessages(chatId, roomId, before, limit);
    }

    @GetMapping("/public/resource/file")
    public ResponseEntity<@Nullable Resource> getResourceFile(@RequestParam("id") long id) {
        return oscServerReadService.getResourceFile(id);
    }

    @GetMapping("/private/request")
    public ResponseEntity<@Nullable OscApiRequest> getRequest(@AuthenticationPrincipal @NonNull OscApiChatUser me,
                                                    @RequestParam("requestId") long requestId) {
        return oscServerReadService.getRequest(me, requestId);
    }

    @GetMapping("/private/request/requests")
    public ResponseEntity<@NonNull List<@NonNull Long>> getRequests(@AuthenticationPrincipal @NonNull OscApiChatUser me) {
        return oscServerReadService.getRequests(me);
    }

    @GetMapping("/private/friends")
    public ResponseEntity<@NonNull List<@NonNull Long>> getFriends(@AuthenticationPrincipal @NonNull OscApiChatUser me) {
        return oscServerReadService.getFriends(me);
    }

    @GetMapping("/private/chats")
    public ResponseEntity<@NonNull List<@NonNull Long>> getChats(@AuthenticationPrincipal @NonNull OscApiChatUser me) {
        return oscServerReadService.getChats(me);
    }

    @GetMapping("/private/rooms")
    public ResponseEntity<@NonNull List<@NonNull Long>> getRooms(@AuthenticationPrincipal @NonNull OscApiChatUser me) {
        return oscServerReadService.getRooms(me);
    }

}
