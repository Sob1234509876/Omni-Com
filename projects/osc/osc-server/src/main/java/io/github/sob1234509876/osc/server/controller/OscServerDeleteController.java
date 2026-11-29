package io.github.sob1234509876.osc.server.controller;

import io.github.sob1234509876.osc.api.social.OscApiChat;
import io.github.sob1234509876.osc.api.social.OscApiChatUser;
import io.github.sob1234509876.osc.api.social.OscApiRoom;
import io.github.sob1234509876.osc.api.social.OscApiRoomUser;
import io.github.sob1234509876.osc.server.service.OscServerDeleteService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Data
@NoArgsConstructor
@RequiredArgsConstructor
@RestController
public class OscServerDeleteController {

    @NonNull
    private OscServerDeleteService oscServerDeleteService;

    @DeleteMapping("/private/chat/delete-chat")
    public ResponseEntity<@Nullable OscApiChat> deleteChat(@AuthenticationPrincipal @NonNull OscApiChatUser me,
                                                 @RequestParam("chatId") long chatId) {
        return oscServerDeleteService.deleteChat(me, chatId);
    }

    @DeleteMapping("/private/room/delete-room")
    public ResponseEntity<@Nullable OscApiRoom> deleteRoom(@AuthenticationPrincipal @NonNull OscApiChatUser me,
                                                 @RequestParam("roomId") long roomId) {
        return oscServerDeleteService.deleteRoom(me, roomId);
    }

    @DeleteMapping("/private/room/remove-user")
    public ResponseEntity<@Nullable OscApiRoomUser> removeUser(@AuthenticationPrincipal @NonNull OscApiChatUser me,
                                                     @RequestParam("roomId") long roomId,
                                                     @RequestParam("userId") long userId) {
        return oscServerDeleteService.removeUser(me, roomId, userId);
    }

}
