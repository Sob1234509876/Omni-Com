package io.github.sob1234509876.osa.server.service;

import io.github.sob1234509876.osa.api.OsaApiAvatarDao;
import io.github.sob1234509876.osa.api.OsaApiDetailsUpdate;
import io.github.sob1234509876.osa.api.OsaApiEmailUpdate;
import io.github.sob1234509876.osa.api.OsaApiPasswordUpdate;
import io.github.sob1234509876.osa.api.OsaApiUser;
import io.github.sob1234509876.osa.api.OsaApiUserDao;
import io.github.sob1234509876.osa.server.dao.ftp.OsaServerFtpProfileResourceDao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Plain unit test: no Spring context, the DAOs, the FTP profile dao and the encoder are
// Mockito mocks (the starter provides Mockito and MockMultipartFile). Covers the private
// profile endpoints' service methods: the success path and every pinned failure branch.
class OsaServerUpdateServiceTest {

    private OsaServerUpdateService serviceWith(OsaApiUserDao userDao, OsaServerFtpProfileResourceDao profileResourceDao, PasswordEncoder passwordEncoder) {
        return new OsaServerUpdateService(userDao, mock(OsaApiAvatarDao.class), profileResourceDao, mock(OsaServerUtilityService.class), passwordEncoder);
    }

    private OsaApiUser userWithHash(String passwordHash) {
        var user = new OsaApiUser();
        user.setId(5);
        user.setPassword(passwordHash);
        user.setUsername("5");
        user.setAuthorities(List.of());
        user.setEnabled(true);
        return user;
    }

    private String descriptionOf(ResponseEntity<?> res) {
        return res.getHeaders()
                .getFirst("description");
    }

    @Test
    @DisplayName("updateDetails applies a valid gender and birthday to the saved user")
    void updateDetailsAppliesValidValues() {
        var userDao = mock(OsaApiUserDao.class);
        var service = serviceWith(userDao, mock(OsaServerFtpProfileResourceDao.class), mock(PasswordEncoder.class));
        var details = new OsaApiDetailsUpdate();
        details.setGender("male");
        details.setBirthday("2012-01-01");

        var res = service.updateDetails(userWithHash("hash"), details);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        var saved = ArgumentCaptor.forClass(OsaApiUser.class);
        verify(userDao).save(saved.capture());
        assertEquals("male", saved.getValue()
                .getGender());
        assertEquals("2012-01-01", saved.getValue()
                .getBirthday());
    }

    @Test
    @DisplayName("updateDetails nulls clear the stored values instead of being skipped")
    void updateDetailsNullsClearStoredValues() {
        var userDao = mock(OsaApiUserDao.class);
        var service = serviceWith(userDao, mock(OsaServerFtpProfileResourceDao.class), mock(PasswordEncoder.class));
        var user = userWithHash("hash");
        user.setGender("female");
        user.setBirthday("2000-02-29");
        var details = new OsaApiDetailsUpdate();

        var res = service.updateDetails(user, details);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        var saved = ArgumentCaptor.forClass(OsaApiUser.class);
        verify(userDao).save(saved.capture());
        assertNull(saved.getValue()
                .getGender());
        assertNull(saved.getValue()
                .getBirthday());
    }

    @Test
    @DisplayName("updateDetails rejects a gender outside the closed set")
    void updateDetailsRejectsUnknownGender() {
        var userDao = mock(OsaApiUserDao.class);
        var service = serviceWith(userDao, mock(OsaServerFtpProfileResourceDao.class), mock(PasswordEncoder.class));
        var details = new OsaApiDetailsUpdate();
        details.setGender("dragon");

        var res = service.updateDetails(userWithHash("hash"), details);

        assertEquals(HttpStatus.BAD_REQUEST, res.getStatusCode());
        assertEquals("Unknown gender", descriptionOf(res));
        verify(userDao, never()).save(any());
    }

    @Test
    @DisplayName("updateDetails rejects a birthday that is not yyyy-MM-dd")
    void updateDetailsRejectsNonIsoBirthday() {
        var userDao = mock(OsaApiUserDao.class);
        var service = serviceWith(userDao, mock(OsaServerFtpProfileResourceDao.class), mock(PasswordEncoder.class));
        var details = new OsaApiDetailsUpdate();
        details.setBirthday("01/02/2003");

        var res = service.updateDetails(userWithHash("hash"), details);

        assertEquals(HttpStatus.BAD_REQUEST, res.getStatusCode());
        assertEquals("Birthday is not yyyy-MM-dd", descriptionOf(res));
        verify(userDao, never()).save(any());
    }

    @Test
    @DisplayName("updateEmail stores a valid email after the old password checks out")
    void updateEmailAppliesValidEmail() {
        var userDao = mock(OsaApiUserDao.class);
        var passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.matches("old", "hash")).thenReturn(true);
        var service = serviceWith(userDao, mock(OsaServerFtpProfileResourceDao.class), passwordEncoder);
        var update = new OsaApiEmailUpdate("old");
        update.setEmail("me@example.com");

        var res = service.updateEmail(userWithHash("hash"), update);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        var saved = ArgumentCaptor.forClass(OsaApiUser.class);
        verify(userDao).save(saved.capture());
        assertEquals("me@example.com", saved.getValue()
                .getEmail());
    }

    @Test
    @DisplayName("updateEmail 401s when the old password does not match")
    void updateEmailRejectsWrongOldPassword() {
        var userDao = mock(OsaApiUserDao.class);
        var passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);
        var service = serviceWith(userDao, mock(OsaServerFtpProfileResourceDao.class), passwordEncoder);
        var update = new OsaApiEmailUpdate("wrong");
        update.setEmail("me@example.com");

        var res = service.updateEmail(userWithHash("hash"), update);

        assertEquals(HttpStatus.UNAUTHORIZED, res.getStatusCode());
        assertEquals("Entered old password does not match the old password.", descriptionOf(res));
        verify(userDao, never()).save(any());
    }

    @Test
    @DisplayName("updateEmail rejects null, blank and at-sign-less emails")
    void updateEmailRejectsInvalidEmail() {
        var userDao = mock(OsaApiUserDao.class);
        var passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.matches("old", "hash")).thenReturn(true);
        var service = serviceWith(userDao, mock(OsaServerFtpProfileResourceDao.class), passwordEncoder);
        var user = userWithHash("hash");

        var none = new OsaApiEmailUpdate("old");
        var blank = new OsaApiEmailUpdate("old");
        blank.setEmail("   ");
        var noAt = new OsaApiEmailUpdate("old");
        noAt.setEmail("me.example.com");

        assertEquals(HttpStatus.BAD_REQUEST, service.updateEmail(user, none).getStatusCode());
        assertEquals("Email is invalid", descriptionOf(service.updateEmail(user, blank)));
        assertEquals("Email is invalid", descriptionOf(service.updateEmail(user, noAt)));
        verify(userDao, never()).save(any());
    }

    @Test
    @DisplayName("updatePassword saves the encoded new password after both checks pass")
    void updatePasswordEncodesAndSavesNewPassword() {
        var userDao = mock(OsaApiUserDao.class);
        var passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.matches("old", "hash")).thenReturn(true);
        when(passwordEncoder.matches("new", "hash")).thenReturn(false);
        when(passwordEncoder.encode("new")).thenReturn("encoded");
        var service = serviceWith(userDao, mock(OsaServerFtpProfileResourceDao.class), passwordEncoder);

        var res = service.updatePassword(userWithHash("hash"), new OsaApiPasswordUpdate("old", "new"));

        assertEquals(HttpStatus.OK, res.getStatusCode());
        var saved = ArgumentCaptor.forClass(OsaApiUser.class);
        verify(userDao).save(saved.capture());
        assertEquals("encoded", saved.getValue()
                .getPassword());
    }

    @Test
    @DisplayName("updatePassword 401s when the old password does not match")
    void updatePasswordRejectsWrongOldPassword() {
        var userDao = mock(OsaApiUserDao.class);
        var passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);
        var service = serviceWith(userDao, mock(OsaServerFtpProfileResourceDao.class), passwordEncoder);

        var res = service.updatePassword(userWithHash("hash"), new OsaApiPasswordUpdate("wrong", "new"));

        assertEquals(HttpStatus.UNAUTHORIZED, res.getStatusCode());
        assertEquals("Entered old password does not match the old password.", descriptionOf(res));
        verify(userDao, never()).save(any());
    }

    @Test
    @DisplayName("updatePassword 401s when the new password equals the old one")
    void updatePasswordRejectsUnchangedPassword() {
        var userDao = mock(OsaApiUserDao.class);
        var passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.matches("same", "hash")).thenReturn(true);
        var service = serviceWith(userDao, mock(OsaServerFtpProfileResourceDao.class), passwordEncoder);

        var res = service.updatePassword(userWithHash("hash"), new OsaApiPasswordUpdate("same", "same"));

        assertEquals(HttpStatus.UNAUTHORIZED, res.getStatusCode());
        assertEquals("Old password matches new password", descriptionOf(res));
        verify(userDao, never()).save(any());
    }

    @Test
    @DisplayName("updateBio forwards the UTF-8 text to the profile dao")
    void updateBioSavesUploadedText() throws IOException {
        var profileResourceDao = mock(OsaServerFtpProfileResourceDao.class);
        var service = serviceWith(mock(OsaApiUserDao.class), profileResourceDao, mock(PasswordEncoder.class));
        var file = new MockMultipartFile("file", "bio.md", "text/markdown", "# hi".getBytes(StandardCharsets.UTF_8));

        var res = service.updateBio(userWithHash("hash"), file);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        verify(profileResourceDao).saveBio(5, "# hi");
    }

    @Test
    @DisplayName("updateBio rejects an empty upload")
    void updateBioRejectsEmptyFile() throws IOException {
        var profileResourceDao = mock(OsaServerFtpProfileResourceDao.class);
        var service = serviceWith(mock(OsaApiUserDao.class), profileResourceDao, mock(PasswordEncoder.class));
        var file = new MockMultipartFile("file", "bio.md", "text/markdown", new byte[0]);

        var res = service.updateBio(userWithHash("hash"), file);

        assertEquals(HttpStatus.BAD_REQUEST, res.getStatusCode());
        assertEquals("Bio is empty", descriptionOf(res));
        verify(profileResourceDao, never()).saveBio(anyLong(), any());
    }

    @Test
    @DisplayName("updateBio rejects uploads past the 256 KiB budget")
    void updateBioRejectsOversizedFile() throws IOException {
        var profileResourceDao = mock(OsaServerFtpProfileResourceDao.class);
        var service = serviceWith(mock(OsaApiUserDao.class), profileResourceDao, mock(PasswordEncoder.class));
        var file = new MockMultipartFile("file", "bio.md", "text/markdown", new byte[OsaServerUpdateService.BIO_MAX_SIZE + 1]);

        var res = service.updateBio(userWithHash("hash"), file);

        assertEquals(HttpStatus.BAD_REQUEST, res.getStatusCode());
        assertEquals("Bio too large", descriptionOf(res));
        verify(profileResourceDao, never()).saveBio(anyLong(), any());
    }

    @Test
    @DisplayName("updateBackground forwards the image bytes to the profile dao")
    void updateBackgroundSavesUploadedImage() throws IOException {
        var profileResourceDao = mock(OsaServerFtpProfileResourceDao.class);
        var service = serviceWith(mock(OsaApiUserDao.class), profileResourceDao, mock(PasswordEncoder.class));
        var data = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47};
        var file = new MockMultipartFile("file", "bg.png", "image/png", data);

        var res = service.updateBackground(userWithHash("hash"), file);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        verify(profileResourceDao).saveBackground(5, data);
    }

    @Test
    @DisplayName("updateBackground rejects uploads without an image/ content type")
    void updateBackgroundRejectsNonImageContentType() throws IOException {
        var profileResourceDao = mock(OsaServerFtpProfileResourceDao.class);
        var service = serviceWith(mock(OsaApiUserDao.class), profileResourceDao, mock(PasswordEncoder.class));

        var text = new MockMultipartFile("file", "bg.txt", "text/plain", new byte[]{1});
        var untyped = new MockMultipartFile("file", "bg.bin", null, new byte[]{1});

        assertEquals(HttpStatus.BAD_REQUEST, service.updateBackground(userWithHash("hash"), text).getStatusCode());
        assertEquals("Background has a non image content type", descriptionOf(service.updateBackground(userWithHash("hash"), untyped)));
        verify(profileResourceDao, never()).saveBackground(anyLong(), any());
    }

    @Test
    @DisplayName("updateBackground rejects uploads past the 8 MiB budget")
    void updateBackgroundRejectsOversizedFile() throws IOException {
        var profileResourceDao = mock(OsaServerFtpProfileResourceDao.class);
        var service = serviceWith(mock(OsaApiUserDao.class), profileResourceDao, mock(PasswordEncoder.class));
        var file = new MockMultipartFile("file", "bg.png", "image/png", new byte[OsaServerUpdateService.BACKGROUND_MAX_SIZE + 1]);

        var res = service.updateBackground(userWithHash("hash"), file);

        assertEquals(HttpStatus.BAD_REQUEST, res.getStatusCode());
        assertEquals("Background too large", descriptionOf(res));
        verify(profileResourceDao, never()).saveBackground(anyLong(), any());
    }

}
