package io.github.sob1234509876.osc.server.service;

import io.github.sob1234509876.osc.api.social.OscApiChatUser;
import io.github.sob1234509876.osc.api.social.OscApiRoom;
import io.github.sob1234509876.osc.api.social.OscApiRoomDao;
import io.github.sob1234509876.osc.api.social.OscApiRoomUser;
import io.github.sob1234509876.osc.api.social.OscApiRoomUserDao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Plain unit test: no Spring context and no Mongo, the DAOs are Mockito mocks. Covers the
// admin shield: only the room owner may remove or mute an admin.
class OscServerModerationTest {

    private static final long ROOM_ID = 1L;
    private static final long OWNER_ID = 10L;
    private static final long ADMIN_ID = 11L;
    private static final long OTHER_ADMIN_ID = 14L;
    private static final long MEMBER_ID = 12L;

    private final OscApiRoomDao roomDao = mock(OscApiRoomDao.class);
    private final OscApiRoomUserDao roomUserDao = mock(OscApiRoomUserDao.class);

    private OscApiChatUser me(long id) {
        var me = new OscApiChatUser();

        me.setId(id);
        return me;
    }

    private OscApiRoomUser member(long userId, boolean admin) {
        var member = new OscApiRoomUser();

        member.setId(userId * 100);
        member.setRoomId(ROOM_ID);
        member.setUserId(userId);
        member.setAdmin(admin);
        return member;
    }

    private void roomWith(OscApiRoomUser... members) {
        var room = new OscApiRoom();

        room.setId(ROOM_ID);
        room.setOwnerId(OWNER_ID);
        when(roomDao.findById(ROOM_ID)).thenReturn(Optional.of(room));
        when(roomUserDao.save(any(OscApiRoomUser.class))).thenAnswer(invocation -> invocation.getArgument(0));
        for (var member : members)
            when(roomUserDao.findByRoomIdAndUserId(ROOM_ID, member.getUserId())).thenReturn(Optional.of(member));
    }

    private OscServerDeleteService deleteService() {
        return new OscServerDeleteService(
                mock(io.github.sob1234509876.osc.api.social.OscApiChatDao.class),
                roomDao,
                roomUserDao,
                mock(io.github.sob1234509876.osc.api.resource.OscApiMessageDao.class),
                mock(OscServerEventBusService.class));
    }

    private OscServerUpdateService updateService() {
        return new OscServerUpdateService(
                mock(io.github.sob1234509876.osc.api.social.OscApiChatUserDao.class),
                roomDao,
                roomUserDao,
                mock(io.github.sob1234509876.osc.api.request.OscApiRequestDao.class),
                mock(io.github.sob1234509876.osc.api.social.OscApiFriendLinkDao.class),
                mock(OscServerEventBusService.class));
    }

    @Test
    @DisplayName("管理员不能移出其他管理员：403，房主可以")
    void onlyTheOwnerRemovesAdmins() {
        // Two distinct admins: an admin targeting themselves is a plain self-leave, which the
        // endpoint never restricts.
        roomWith(member(OWNER_ID, false), member(ADMIN_ID, true), member(OTHER_ADMIN_ID, true));
        var service = deleteService();

        var refused = service.removeUser(me(ADMIN_ID), ROOM_ID, OTHER_ADMIN_ID);

        assertEquals(403, refused.getStatusCode().value());
        verify(roomUserDao, never()).delete(any(OscApiRoomUser.class));

        var allowed = service.removeUser(me(OWNER_ID), ROOM_ID, OTHER_ADMIN_ID);

        assertEquals(200, allowed.getStatusCode().value());
        verify(roomUserDao).delete(any(OscApiRoomUser.class));
    }

    @Test
    @DisplayName("管理员仍可移出普通成员；成员自己退出不受限")
    void adminsStillRemovePlainMembers() {
        var plain = member(MEMBER_ID, false);

        roomWith(member(OWNER_ID, false), member(ADMIN_ID, true), plain);
        var service = deleteService();

        assertEquals(200, service.removeUser(me(ADMIN_ID), ROOM_ID, MEMBER_ID).getStatusCode().value());

        var self = member(13L, false);

        roomWith(member(OWNER_ID, false), self);
        assertEquals(200, service.removeUser(me(13L), ROOM_ID, 13L).getStatusCode().value());
    }

    @Test
    @DisplayName("管理员不能禁言其他管理员：403，房主可以")
    void onlyTheOwnerMutesAdmins() {
        roomWith(member(OWNER_ID, false), member(ADMIN_ID, true), member(OTHER_ADMIN_ID, true));
        var service = updateService();

        var refused = service.mute(me(ADMIN_ID), ROOM_ID, OTHER_ADMIN_ID, 10L);

        assertEquals(403, refused.getStatusCode().value());
        verify(roomUserDao, never()).save(any(OscApiRoomUser.class));

        ResponseEntity<OscApiRoomUser> allowed = service.mute(me(OWNER_ID), ROOM_ID, OTHER_ADMIN_ID, 10L);

        assertEquals(200, allowed.getStatusCode().value());
        assertNotNull(allowed.getBody());
        assertNotNull(allowed.getBody().getMutedUntil());
        assertTrue(allowed.getBody().getMutedUntil().isAfter(java.time.Instant.now()));
    }

    @Test
    @DisplayName("管理员仍可禁言普通成员")
    void adminsStillMutePlainMembers() {
        roomWith(member(OWNER_ID, false), member(ADMIN_ID, true), member(MEMBER_ID, false));

        assertEquals(200, updateService().mute(me(ADMIN_ID), ROOM_ID, MEMBER_ID, 10L).getStatusCode().value());
    }
}
