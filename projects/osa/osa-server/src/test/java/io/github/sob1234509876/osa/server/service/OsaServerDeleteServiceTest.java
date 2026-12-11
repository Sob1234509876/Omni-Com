package io.github.sob1234509876.osa.server.service;

import io.github.sob1234509876.osa.api.OsaApiAvatarDao;
import io.github.sob1234509876.osa.api.OsaApiUser;
import io.github.sob1234509876.osa.api.OsaApiUserDao;
import io.github.sob1234509876.osa.server.dao.ftp.OsaServerFtpProfileResourceDao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Plain unit test for the FTP-backed background deletion the avatar delete endpoint mirrors.
class OsaServerDeleteServiceTest {

    private OsaServerDeleteService serviceWithDao(OsaServerFtpProfileResourceDao profileResourceDao) {
        return new OsaServerDeleteService(mock(OsaApiUserDao.class), mock(OsaApiAvatarDao.class), profileResourceDao, mock(PasswordEncoder.class));
    }

    private OsaApiUser userWithId(long id) {
        var user = new OsaApiUser();
        user.setId(id);
        user.setPassword("hash");
        user.setUsername("5");
        user.setAuthorities(List.of());
        return user;
    }

    @Test
    @DisplayName("deleteBackground removes an existing remote file")
    void deleteBackgroundRemovesExistingFile() {
        var profileResourceDao = mock(OsaServerFtpProfileResourceDao.class);
        when(profileResourceDao.existsBackground(5)).thenReturn(true);
        var service = serviceWithDao(profileResourceDao);

        ResponseEntity<Void> res = service.deleteBackground(userWithId(5));

        assertEquals(HttpStatus.OK, res.getStatusCode());
        verify(profileResourceDao).deleteBackground(5);
    }

    @Test
    @DisplayName("deleteBackground 404s with a description when nothing is stored")
    void deleteBackgroundRejectsMissingFile() {
        var profileResourceDao = mock(OsaServerFtpProfileResourceDao.class);
        // Unstubbed existsBackground answers false, matching a user with no background.
        var service = serviceWithDao(profileResourceDao);

        ResponseEntity<Void> res = service.deleteBackground(userWithId(5));

        assertEquals(HttpStatus.NOT_FOUND, res.getStatusCode());
        assertEquals("Background not found", res.getHeaders()
                .getFirst("description"));
        verify(profileResourceDao, never()).deleteBackground(anyLong());
    }

}
