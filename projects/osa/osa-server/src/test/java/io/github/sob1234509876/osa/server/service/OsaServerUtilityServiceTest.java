package io.github.sob1234509876.osa.server.service;

import io.github.sob1234509876.osa.server.component.OsaServerPropertyComponent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// Covers the FTP path assembly the profile resource dao leans on: the prefixes come from the
// property component, the bio carries a .md suffix, the background stays extensionless.
class OsaServerUtilityServiceTest {

    private OsaServerUtilityService serviceWith(OsaServerPropertyComponent properties) {
        return new OsaServerUtilityService(properties, mock(PasswordEncoder.class));
    }

    @Test
    @DisplayName("bio path appends the .md suffix under the configured prefix")
    void bioPathCarriesMarkdownSuffix() {
        var properties = mock(OsaServerPropertyComponent.class);
        when(properties.getBioFtpPathPrefix()).thenReturn("osa-bio");
        var service = serviceWith(properties);

        assertEquals("osa-bio/5.md", service.newBioFtpPath("5"));
        assertEquals("osa-bio/5.md", service.getBioFtpPath("5"));
    }

    @Test
    @DisplayName("background path is extensionless under the configured prefix")
    void backgroundPathIsExtensionless() {
        var properties = mock(OsaServerPropertyComponent.class);
        when(properties.getBackgroundFtpPathPrefix()).thenReturn("osa-background");
        var service = serviceWith(properties);

        assertEquals("osa-background/5", service.newBackgroundFtpPath("5"));
        assertEquals("osa-background/5", service.getBackgroundFtpPath("5"));
    }

}
