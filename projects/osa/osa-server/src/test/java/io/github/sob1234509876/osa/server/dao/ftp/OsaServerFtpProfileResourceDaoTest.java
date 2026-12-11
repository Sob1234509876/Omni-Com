package io.github.sob1234509876.osa.server.dao.ftp;

import io.github.sob1234509876.osa.server.component.OsaServerPropertyComponent;
import io.github.sob1234509876.osa.server.service.OsaServerUtilityService;
import io.github.sob1234509876.osftp.dao.ftp.FtpTemplate;
import org.apache.commons.net.ftp.FTPFile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Plain unit test: the FtpTemplate is a Mockito mock, the utility service runs real against a
// mocked property component, so the assertions pin the exact remote paths and byte payloads.
class OsaServerFtpProfileResourceDaoTest {

    private OsaServerFtpProfileResourceDao daoWith(FtpTemplate ftpTemplate) {
        var properties = mock(OsaServerPropertyComponent.class);
        when(properties.getBioFtpPathPrefix()).thenReturn("osa-bio");
        when(properties.getBackgroundFtpPathPrefix()).thenReturn("osa-background");
        var utilityService = new OsaServerUtilityService(properties, mock(PasswordEncoder.class));

        return new OsaServerFtpProfileResourceDao(ftpTemplate, utilityService, properties);
    }

    @Test
    @DisplayName("afterPropertiesSet makes both remote directories")
    void afterPropertiesSetMakesBothDirectories() {
        var ftpTemplate = mock(FtpTemplate.class);
        var dao = daoWith(ftpTemplate);

        dao.afterPropertiesSet();

        verify(ftpTemplate).makeDirectories("osa-bio");
        verify(ftpTemplate).makeDirectories("osa-background");
    }

    @Test
    @DisplayName("saveBio writes UTF-8 bytes to the osa-bio markdown path")
    void saveBioWritesUtf8BytesToMarkdownPath() {
        var ftpTemplate = mock(FtpTemplate.class);
        var dao = daoWith(ftpTemplate);

        dao.saveBio(5, "hello");

        verify(ftpTemplate).writeFile(eq("osa-bio/5.md"), argThat((byte[] data) -> "hello".equals(new String(data, StandardCharsets.UTF_8))));
    }

    @Test
    @DisplayName("findBio decodes the stored UTF-8 text back")
    void findBioDecodesStoredText() {
        var ftpTemplate = mock(FtpTemplate.class);
        when(ftpTemplate.getFile("osa-bio/5.md")).thenReturn(new FTPFile());
        when(ftpTemplate.readFile("osa-bio/5.md")).thenReturn("# hi".getBytes(StandardCharsets.UTF_8));
        var dao = daoWith(ftpTemplate);

        assertEquals("# hi", dao.findBio(5).orElseThrow());
    }

    @Test
    @DisplayName("findBio is empty when the remote file is missing")
    void findBioEmptyWhenMissing() {
        var ftpTemplate = mock(FtpTemplate.class);
        var dao = daoWith(ftpTemplate);

        // getFile on an unstubbed mock returns null, which the exists check reads as absent.
        assertTrue(dao.findBio(5).isEmpty());
    }

    @Test
    @DisplayName("saveBackground writes the raw bytes to the extensionless path")
    void saveBackgroundWritesRawBytes() {
        var ftpTemplate = mock(FtpTemplate.class);
        var dao = daoWith(ftpTemplate);
        var data = new byte[]{1, 2, 3};

        dao.saveBackground(5, data);

        verify(ftpTemplate).writeFile(eq("osa-background/5"), same(data));
    }

    @Test
    @DisplayName("findBackground returns the stored bytes")
    void findBackgroundReturnsStoredBytes() {
        var ftpTemplate = mock(FtpTemplate.class);
        var data = new byte[]{9, 8, 7};
        when(ftpTemplate.getFile("osa-background/5")).thenReturn(new FTPFile());
        when(ftpTemplate.readFile("osa-background/5")).thenReturn(data);
        var dao = daoWith(ftpTemplate);

        assertArrayEquals(data, dao.findBackground(5).orElseThrow());
    }

    @Test
    @DisplayName("deleteBackground removes the remote file")
    void deleteBackgroundRemovesRemoteFile() {
        var ftpTemplate = mock(FtpTemplate.class);
        var dao = daoWith(ftpTemplate);

        dao.deleteBackground(5);

        verify(ftpTemplate).deleteFile("osa-background/5");
    }

}
