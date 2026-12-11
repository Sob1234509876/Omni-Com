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

// Plain unit test for the FTP-backed bio and background deletion the avatar delete endpoint mirrors,
// plus the account deletion that has to clean both files up.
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

    @Test
    @DisplayName("deleteBio removes an existing remote file")
    void deleteBioRemovesExistingFile() {
        var profileResourceDao = mock(OsaServerFtpProfileResourceDao.class);
        when(profileResourceDao.existsBio(5)).thenReturn(true);
        var service = serviceWithDao(profileResourceDao);

        ResponseEntity<Void> res = service.deleteBio(userWithId(5));

        assertEquals(HttpStatus.OK, res.getStatusCode());
        verify(profileResourceDao).deleteBio(5);
    }

    @Test
    @DisplayName("deleteBio 404s with a description when nothing is stored")
    void deleteBioRejectsMissingFile() {
        var profileResourceDao = mock(OsaServerFtpProfileResourceDao.class);
        // Unstubbed existsBio answers false, matching a user with no bio.
        var service = serviceWithDao(profileResourceDao);

        ResponseEntity<Void> res = service.deleteBio(userWithId(5));

        assertEquals(HttpStatus.NOT_FOUND, res.getStatusCode());
        assertEquals("Bio not found", res.getHeaders()
                .getFirst("description"));
        verify(profileResourceDao, never()).deleteBio(anyLong());
    }

    @Test
    @DisplayName("deleteProfile removes the stored bio and background together with the account")
    void deleteProfileRemovesBioAndBackground() {
        var userDao = mock(OsaApiUserDao.class);
        var avatarDao = mock(OsaApiAvatarDao.class);
        var profileResourceDao = mock(OsaServerFtpProfileResourceDao.class);
        var passwordEncoder = mock(PasswordEncoder.class);
        when(avatarDao.existsById(5L)).thenReturn(true);
        when(profileResourceDao.existsBackground(5)).thenReturn(true);
        when(profileResourceDao.existsBio(5)).thenReturn(true);
        when(passwordEncoder.matches("old", "hash")).thenReturn(true);
        var service = new OsaServerDeleteService(userDao, avatarDao, profileResourceDao, passwordEncoder);

        ResponseEntity<Void> res = service.deleteProfile(userWithId(5), "old");

        assertEquals(HttpStatus.OK, res.getStatusCode());
        verify(profileResourceDao).deleteBackground(5);
        verify(profileResourceDao).deleteBio(5);
        verify(avatarDao).deleteById(5L);
        verify(userDao).deleteById(5L);
    }

    @Test
    @DisplayName("deleteProfile touches nothing when the password is wrong")
    void deleteProfileRejectsWrongPassword() {
        var userDao = mock(OsaApiUserDao.class);
        var avatarDao = mock(OsaApiAvatarDao.class);
        var profileResourceDao = mock(OsaServerFtpProfileResourceDao.class);
        var passwordEncoder = mock(PasswordEncoder.class);
        // Unstubbed matches answers false, so the whole cleanup must be skipped.
        var service = new OsaServerDeleteService(userDao, avatarDao, profileResourceDao, passwordEncoder);

        ResponseEntity<Void> res = service.deleteProfile(userWithId(5), "wrong");

        assertEquals(HttpStatus.UNAUTHORIZED, res.getStatusCode());
        verify(profileResourceDao, never()).deleteBackground(anyLong());
        verify(profileResourceDao, never()).deleteBio(anyLong());
        verify(avatarDao, never()).deleteById(anyLong());
        verify(userDao, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("deleteProfile skips the FTP cleanup when no bio or background is stored")
    void deleteProfileSkipsMissingBioAndBackground() {
        var userDao = mock(OsaApiUserDao.class);
        var avatarDao = mock(OsaApiAvatarDao.class);
        var profileResourceDao = mock(OsaServerFtpProfileResourceDao.class);
        var passwordEncoder = mock(PasswordEncoder.class);
        // Unstubbed exists* answers false, matching a user that never uploaded either file.
        when(passwordEncoder.matches("old", "hash")).thenReturn(true);
        var service = new OsaServerDeleteService(userDao, avatarDao, profileResourceDao, passwordEncoder);

        ResponseEntity<Void> res = service.deleteProfile(userWithId(5), "old");

        assertEquals(HttpStatus.OK, res.getStatusCode());
        verify(profileResourceDao, never()).deleteBackground(anyLong());
        verify(profileResourceDao, never()).deleteBio(anyLong());
        verify(userDao).deleteById(5L);
    }

}
