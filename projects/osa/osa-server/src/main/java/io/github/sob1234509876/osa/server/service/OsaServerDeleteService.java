package io.github.sob1234509876.osa.server.service;

import io.github.sob1234509876.osa.api.OsaApiAvatarDao;
import io.github.sob1234509876.osa.api.OsaApiUser;
import io.github.sob1234509876.osa.api.OsaApiUserDao;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Data
@NoArgsConstructor
@RequiredArgsConstructor
@Service
public class OsaServerDeleteService {

    @NonNull
    private OsaApiUserDao userDao;

    @NonNull
    private OsaApiAvatarDao avatarDao;

    @NonNull
    private PasswordEncoder passwordEncoder;

    // The controller resolved the full user by the principal's username (the OSA user id
    // string) before calling in, so the copy here keeps id and password hash.
    public ResponseEntity<Void> deleteProfile(@NonNull OsaApiUser user, @NonNull String password) {
        var tmp = new OsaApiUser(user);

        if (!passwordEncoder.matches(password, tmp.getPassword()))
            return ResponseEntity.status(401)
                    .header("description","Wrong username or password")
                    .build();

        deleteAvatar(tmp);
        userDao.deleteById(tmp.getId());

        return ResponseEntity.ok(null);
    }

    public ResponseEntity<Void> deleteAvatar(@NonNull OsaApiUser user) {
        var tmp = new OsaApiUser(user);

        if (!avatarDao.existsById(tmp.getId()))
            return ResponseEntity.badRequest()
                    .header("description","User doesn't exist")
                    .build();

        avatarDao.deleteById(tmp.getId());

        return ResponseEntity.ok(null);
    }

}
