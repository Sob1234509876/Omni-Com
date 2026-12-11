package io.github.sob1234509876.osa.server.service;

import io.github.sob1234509876.osa.api.OsaApiAvatarDao;
import io.github.sob1234509876.osa.api.OsaApiUserDao;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// Plain unit test: no Spring context and no Mongo, the DAOs are Mockito mocks (the starter
// provides Mockito). Covers the principal-to-user back lookup the private endpoints rely on.
class OsaServerReadServiceTest {

    private OsaServerReadService serviceWithDao(OsaApiUserDao userDao) {
        return new OsaServerReadService(userDao, mock(OsaApiAvatarDao.class), mock(OsaServerUtilityService.class));
    }

    @Test
    @DisplayName("userById returns empty for an id no user carries")
    void userByIdUnknownIdIsEmpty() {
        var service = serviceWithDao(mock(OsaApiUserDao.class));

        // Mockito's default answer fills unstubbed Optional returns with Optional.empty(),
        // so findById on the unknown id never finds anyone.
        assertTrue(service.userById("1234567890").isEmpty());
    }

    @Test
    @DisplayName("userById returns empty for a username that is not an id string")
    void userByIdNonNumericUsernameIsEmpty() {
        var service = serviceWithDao(mock(OsaApiUserDao.class));

        assertFalse(service.userById("not-a-number").isPresent());
    }

    @Test
    @DisplayName("currentUserId reads the id from the principal's username when one is present")
    void currentUserIdFromPrincipalUsername() {
        var service = serviceWithDao(mock(OsaApiUserDao.class));

        var principal = mock(UserDetails.class);
        when(principal.getUsername()).thenReturn("1234567890");

        assertEquals("1234567890", service.currentUserId(principal, mock(HttpServletRequest.class)).orElseThrow());
    }

    @Test
    @DisplayName("currentUserId falls back to the JWT subject attribute when the principal is absent")
    void currentUserIdFromSubjectAttributeWithoutPrincipal() {
        var service = serviceWithDao(mock(OsaApiUserDao.class));

        var request = mock(HttpServletRequest.class);
        when(request.getAttribute(OsaServerReadService.SUBJECT_ATTRIBUTE)).thenReturn("9876543210");

        assertEquals("9876543210", service.currentUserId(null, request).orElseThrow());
    }

    @Test
    @DisplayName("currentUserId is empty when neither a principal nor the subject attribute exists")
    void currentUserIdEmptyWithoutAnyIdentity() {
        var service = serviceWithDao(mock(OsaApiUserDao.class));

        assertTrue(service.currentUserId(null, mock(HttpServletRequest.class)).isEmpty());
    }

}
