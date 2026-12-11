package io.github.sob1234509876.osc.server.service;

import io.github.sob1234509876.osa.api.OsaApiUser;
import io.github.sob1234509876.osc.api.social.OscApiChatUser;
import io.github.sob1234509876.osc.api.social.OscApiChatUserDao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Plain unit test: no Spring context and no Mongo, the DAO is a Mockito mock (the starter
// provides Mockito). Covers the lazy chat-user registration the private endpoints rely on.
class OscServerChatUserServiceTest {

    private OsaApiUser principal(String id) {
        var me = new OsaApiUser(List.of(), "", id);

        me.setId(Long.parseLong(id));
        return me;
    }

    @Test
    @DisplayName("currentChatUser registers an unseen OSA identity and returns it with the id from the JWT subject")
    void currentChatUserLazyCreatesUnknownUser() {
        var dao = mock(OscApiChatUserDao.class);

        // Mockito's default answer fills unstubbed Optional returns with Optional.empty(),
        // and save echoes its argument back.
        when(dao.save(any(OscApiChatUser.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var service = new OscServerChatUserService(dao);
        var chatUser = service.currentChatUser(principal("42"));

        var saved = ArgumentCaptor.forClass(OscApiChatUser.class);
        verify(dao).save(saved.capture());

        assertEquals(42, saved.getValue().getId());
        assertEquals(42, chatUser.getId());
    }

    @Test
    @DisplayName("currentChatUser returns the stored chat user untouched when it already exists")
    void currentChatUserReturnsExistingUserWithoutSaving() {
        var dao = mock(OscApiChatUserDao.class);
        var stored = new OscApiChatUser();

        stored.setId(7);
        stored.setBio("hello");

        when(dao.findById(7L)).thenReturn(Optional.of(stored));

        var service = new OscServerChatUserService(dao);
        var chatUser = service.currentChatUser(principal("7"));

        assertSame(stored, chatUser);
        verify(dao, never()).save(any(OscApiChatUser.class));
    }

}
