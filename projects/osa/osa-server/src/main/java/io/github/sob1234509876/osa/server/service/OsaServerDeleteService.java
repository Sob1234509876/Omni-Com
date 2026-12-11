package io.github.sob1234509876.osa.server.service;

import io.github.sob1234509876.osa.api.OsaApiAvatarDao;
import io.github.sob1234509876.osa.api.OsaApiUser;
import io.github.sob1234509876.osa.api.OsaApiUserDao;
import io.github.sob1234509876.osa.server.dao.ftp.OsaServerFtpProfileResourceDao;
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
    private OsaServerFtpProfileResourceDao profileResourceDao;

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

        // Account deletion must not leave the FTP profile files behind: a bio outliving its
        // user is a privacy leak. Both files are optional, so each is checked first.
        if (profileResourceDao.existsBackground(tmp.getId()))
            profileResourceDao.deleteBackground(tmp.getId());

        if (profileResourceDao.existsBio(tmp.getId()))
            profileResourceDao.deleteBio(tmp.getId());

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

    // Copied from deleteAvatar, added some tweaks: the background lives on FTP, not Mongo.
    public ResponseEntity<Void> deleteBackground(@NonNull OsaApiUser user) {
        var tmp = new OsaApiUser(user);

        if (!profileResourceDao.existsBackground(tmp.getId()))
            return ResponseEntity.notFound()
                    .header("description", "Background not found")
                    .build();

        profileResourceDao.deleteBackground(tmp.getId());

        return ResponseEntity.ok(null);
    }

    // Same shape as deleteBackground: the bio is the other single-file resource of that dao.
    public ResponseEntity<Void> deleteBio(@NonNull OsaApiUser user) {
        var tmp = new OsaApiUser(user);

        if (!profileResourceDao.existsBio(tmp.getId()))
            return ResponseEntity.notFound()
                    .header("description", "Bio not found")
                    .build();

        profileResourceDao.deleteBio(tmp.getId());

        return ResponseEntity.ok(null);
    }

}
