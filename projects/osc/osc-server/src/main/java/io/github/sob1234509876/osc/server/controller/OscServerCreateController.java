package io.github.sob1234509876.osc.server.controller;

import io.github.sob1234509876.osc.api.social.OscApiChatUser;
import io.github.sob1234509876.osc.api.resource.OscApiFileResource;
import io.github.sob1234509876.osc.api.resource.OscApiMessage;
import io.github.sob1234509876.osc.api.request.OscApiRequest;
import io.github.sob1234509876.osc.api.social.OscApiRoom;
import io.github.sob1234509876.osc.server.service.OscServerCreateService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Data
@NoArgsConstructor
@RequiredArgsConstructor
@RestController
public class OscServerCreateController {

    @NonNull
    private OscServerCreateService oscServerCreateService;

    @PostMapping("/private/room/create-room")
    public ResponseEntity<@Nullable OscApiRoom> createRoom(@AuthenticationPrincipal @NonNull OscApiChatUser me,
                                                 @RequestParam("name") @NonNull String name,
                                                 @RequestParam(value = "info", required = false) String info) {
        return oscServerCreateService.createRoom(me, name, info);
    }

    @PostMapping("/private/upload-message")
    public ResponseEntity<@Nullable OscApiMessage> uploadMessage(@AuthenticationPrincipal @NonNull OscApiChatUser me,
                                                       @RequestParam(value = "userId", required = false) Long userId,
                                                       @RequestParam(value = "chatId", required = false) Long chatId,
                                                       @RequestParam(value = "roomId", required = false) Long roomId,
                                                       @RequestParam("type") @NonNull String type,
                                                       @RequestParam(value = "content", required = false) String content,
                                                       @RequestParam(value = "fileId", required = false) Long fileId) {
        return oscServerCreateService.uploadMessage(me, userId, chatId, roomId, type, content, fileId);
    }

    @PostMapping("/private/upload-file")
    public ResponseEntity<@Nullable OscApiFileResource> uploadFile(@AuthenticationPrincipal @NonNull OscApiChatUser me,
                                                         @RequestParam("file") @NonNull MultipartFile file) {
        return oscServerCreateService.uploadFile(me, file);
    }

    @PostMapping("/private/request/operation/request-be-friends")
    public ResponseEntity<@Nullable OscApiRequest> requestBeFriends(@AuthenticationPrincipal @NonNull OscApiChatUser me,
                                                          @RequestParam("userId") long userId) {
        return oscServerCreateService.requestBeFriends(me, userId);
    }

    @PostMapping("/private/request/operation/request-join-room")
    public ResponseEntity<@Nullable OscApiRequest> requestJoinRoom(@AuthenticationPrincipal @NonNull OscApiChatUser me,
                                                         @RequestParam("roomId") long roomId) {
        return oscServerCreateService.requestJoinRoom(me, roomId);
    }

}
