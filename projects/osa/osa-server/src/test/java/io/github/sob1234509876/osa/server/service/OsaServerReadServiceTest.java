package io.github.sob1234509876.osa.server.service;

import io.github.sob1234509876.osa.api.OsaApiAvatarDao;
import io.github.sob1234509876.osa.api.OsaApiUserDao;
import io.github.sob1234509876.osa.server.dao.ftp.OsaServerFtpProfileResourceDao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// Plain unit test: no Spring context and no Mongo, the DAOs are Mockito mocks (the starter
// provides Mockito). Covers the principal-to-user back lookup the private endpoints rely on
// and the public bio/background reads with their content-type sniffing.
class OsaServerReadServiceTest {

    private OsaServerReadService serviceWithDao(OsaApiUserDao userDao, OsaServerFtpProfileResourceDao profileResourceDao) {
        return new OsaServerReadService(userDao, mock(OsaApiAvatarDao.class), profileResourceDao, mock(OsaServerUtilityService.class));
    }

    private OsaServerReadService serviceWithProfileDao(OsaServerFtpProfileResourceDao profileResourceDao) {
        return serviceWithDao(mock(OsaApiUserDao.class), profileResourceDao);
    }

    @Test
    @DisplayName("userById returns empty for an id no user carries")
    void userByIdUnknownIdIsEmpty() {
        var service = serviceWithProfileDao(mock(OsaServerFtpProfileResourceDao.class));

        // Mockito's default answer fills unstubbed Optional returns with Optional.empty(),
        // so findById on the unknown id never finds anyone.
        assertTrue(service.userById("1234567890").isEmpty());
    }

    @Test
    @DisplayName("userById returns empty for a username that is not an id string")
    void userByIdNonNumericUsernameIsEmpty() {
        var service = serviceWithProfileDao(mock(OsaServerFtpProfileResourceDao.class));

        assertFalse(service.userById("not-a-number").isPresent());
    }

    @Test
    @DisplayName("getBio serves the stored markdown as UTF-8 text/markdown")
    void getBioServesStoredMarkdown() {
        var profileResourceDao = mock(OsaServerFtpProfileResourceDao.class);
        when(profileResourceDao.findBio(5)).thenReturn(Optional.of("# hello"));
        var service = serviceWithProfileDao(profileResourceDao);

        var res = service.getBio(5);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals(new MediaType("text", "markdown", StandardCharsets.UTF_8), res.getHeaders()
                .getContentType());
        assertEquals("# hello", resourceText(res.getBody()));
    }

    @Test
    @DisplayName("getBio 404s with a description when no bio is stored")
    void getBioMissingIsNotFound() {
        var service = serviceWithProfileDao(mock(OsaServerFtpProfileResourceDao.class));

        var res = service.getBio(5);

        assertEquals(HttpStatus.NOT_FOUND, res.getStatusCode());
        assertEquals("Bio not found", res.getHeaders()
                .getFirst("description"));
    }

    @Test
    @DisplayName("getBackground sniffs the content type from the file header magic numbers")
    void getBackgroundSniffsMagicNumbers() {
        var profileResourceDao = mock(OsaServerFtpProfileResourceDao.class);
        when(profileResourceDao.findBackground(1)).thenReturn(Optional.of(pngBytes()));
        when(profileResourceDao.findBackground(2)).thenReturn(Optional.of(jpegBytes()));
        when(profileResourceDao.findBackground(3)).thenReturn(Optional.of(webpBytes()));
        // Four bytes match none of the headers, so this is the generic stream fallback.
        when(profileResourceDao.findBackground(4)).thenReturn(Optional.of(new byte[]{1, 2, 3, 4}));
        var service = serviceWithProfileDao(profileResourceDao);

        assertEquals(MediaType.IMAGE_PNG, service.getBackground(1).getHeaders()
                .getContentType());
        assertEquals(MediaType.IMAGE_JPEG, service.getBackground(2).getHeaders()
                .getContentType());
        assertEquals(MediaType.parseMediaType("image/webp"), service.getBackground(3).getHeaders()
                .getContentType());
        assertEquals(MediaType.APPLICATION_OCTET_STREAM, service.getBackground(4).getHeaders()
                .getContentType());
    }

    @Test
    @DisplayName("getBackground 404s with a description when none is stored")
    void getBackgroundMissingIsNotFound() {
        var service = serviceWithProfileDao(mock(OsaServerFtpProfileResourceDao.class));

        var res = service.getBackground(5);

        assertEquals(HttpStatus.NOT_FOUND, res.getStatusCode());
        assertEquals("Background not found", res.getHeaders()
                .getFirst("description"));
    }

    private String resourceText(Resource body) {
        return new String(((ByteArrayResource) body).getByteArray(), StandardCharsets.UTF_8);
    }

    private byte[] pngBytes() {
        return new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0};
    }

    private byte[] jpegBytes() {
        return new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
    }

    private byte[] webpBytes() {
        // RIFF header, four chunk-size bytes, then the WEBP brand at offsets 8-11.
        return new byte[]{0x52, 0x49, 0x46, 0x46, 0x2A, 0x00, 0x00, 0x00, 0x57, 0x45, 0x42, 0x50, 0x00};
    }

}
