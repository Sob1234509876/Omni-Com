package io.github.sob1234509876.osa.server.service;

import io.github.sob1234509876.osa.api.OsaApiAvatarDao;
import io.github.sob1234509876.osa.api.OsaApiUserDao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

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

}
