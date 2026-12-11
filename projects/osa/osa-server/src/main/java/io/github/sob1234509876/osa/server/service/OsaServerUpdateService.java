package io.github.sob1234509876.osa.server.service;

import io.github.sob1234509876.osa.api.OsaApiAvatar;
import io.github.sob1234509876.osa.api.OsaApiAvatarDao;
import io.github.sob1234509876.osa.api.OsaApiDetailsUpdate;
import io.github.sob1234509876.osa.api.OsaApiEmailUpdate;
import io.github.sob1234509876.osa.api.OsaApiPasswordUpdate;
import io.github.sob1234509876.osa.api.OsaApiStringUserSecurePair;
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
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Data
@NoArgsConstructor
@RequiredArgsConstructor
@Service
public class OsaServerUpdateService {

    public static final int BIO_MAX_SIZE = 256 * 1024;
    public static final int BACKGROUND_MAX_SIZE = 8 * 1024 * 1024;

    @NonNull
    private OsaApiUserDao userDao;

    @NonNull
    private OsaApiAvatarDao avatarDao;

    @NonNull
    private OsaServerFtpProfileResourceDao profileResourceDao;

    @NonNull
    private OsaServerUtilityService osaServerUtilityService;

    @NonNull
    private PasswordEncoder passwordEncoder;

    // The controller resolved the full user by the principal's username (the OSA user id
    // string) before calling in, so the copy here keeps id, email and password hash.
    @SuppressWarnings("ConstantValue")
    public ResponseEntity<Void> updateProfile(@NonNull OsaApiUser user, boolean changeSensitiveField, @NonNull OsaApiStringUserSecurePair nUser) {
        var tmp = new OsaApiUser(user);
        var body = nUser.getBody();

        if (body == null)
            return ResponseEntity.badRequest()
                    .header("description", "User data missing")
                    .build();

        if (changeSensitiveField) {
            if (body.isUnsafe())
                return ResponseEntity.badRequest()
                        .header("description", "User data missing either username, password or authorities")
                        .build();

            if (passwordEncoder.matches(body.getPassword(), tmp.getPassword()))
                return ResponseEntity.status(401)
                        .header("description", "Old password matches new password")
                        .build();

            if (!passwordEncoder.matches(nUser.getPassword(), tmp.getPassword()))
                return ResponseEntity.status(401)
                        .header("description", "Entered old password does not match the old password.")
                        .build();
        } else {
            if (body.getUsername() == null || body.getAuthorities() == null)
                return ResponseEntity.badRequest()
                        .header("description", "User data missing either username or authorities")
                        .build();
        }

        osaServerUtilityService.toSafeUser(tmp, body);

        if (!changeSensitiveField) {
            body.setPassword(tmp.getPassword());
            body.setEmail(tmp.getEmail());
        } else {
            body.setPassword(passwordEncoder.encode(body.getPassword()));

            if (body.getEmail() == null)
                body.setEmail(tmp.getEmail());
        }

        // There are probably concurrent problems, IDK how to fix
        userDao.deleteById(tmp.getId());
        userDao.save(body);

        return ResponseEntity.ok(null);
    }

    // Copied from OsaServerCreateService, added some tweaks
    public ResponseEntity<Void> updateAvatar(@NonNull OsaApiUser user, @NonNull MultipartFile avatar) throws IOException {
        var tmp = new OsaApiUser(user);

        if (!avatarDao.existsById(tmp.getId()))
            return ResponseEntity.notFound()
                    .header("description", "Avatar not found")
                    .build();

        if (avatar.getContentType() == null)
            return ResponseEntity.badRequest()
                    .header("description", "Avatar has no content type")
                    .build();

        if (!avatar.getContentType()
                .startsWith("image"))
            return ResponseEntity.badRequest()
                    .header("description", "Avatar has a non image content type")
                    .build();

        var t = new OsaApiAvatar();
        t.setId(tmp.getId());
        t.setImage(avatar.getBytes());

        avatarDao.save(t);

        return ResponseEntity.ok(null);
    }

    // Unlike the avatar there is no pre-existing file to find: an empty id's bio simply starts
    // existing with this upload, so the checks only guard payload shape and size.
    public ResponseEntity<Void> updateBio(@NonNull OsaApiUser user, @NonNull MultipartFile bio) throws IOException {
        var tmp = new OsaApiUser(user);

        if (bio.isEmpty())
            return ResponseEntity.badRequest()
                    .header("description", "Bio is empty")
                    .build();

        if (bio.getBytes().length > BIO_MAX_SIZE)
            return ResponseEntity.badRequest()
                    .header("description", "Bio too large")
                    .build();

        profileResourceDao.saveBio(tmp.getId(), new String(bio.getBytes(), StandardCharsets.UTF_8));

        return ResponseEntity.ok(null);
    }

    // Copied from updateAvatar, added some tweaks: the file is overwritten unconditionally and
    // the response content type is sniffed back from the stored header, so the upload content
    // type is only validated, never persisted.
    public ResponseEntity<Void> updateBackground(@NonNull OsaApiUser user, @NonNull MultipartFile background) throws IOException {
        var tmp = new OsaApiUser(user);

        if (background.getContentType() == null || !background.getContentType()
                .startsWith("image/"))
            return ResponseEntity.badRequest()
                    .header("description", "Background has a non image content type")
                    .build();

        if (background.getBytes().length > BACKGROUND_MAX_SIZE)
            return ResponseEntity.badRequest()
                    .header("description", "Background too large")
                    .build();

        profileResourceDao.saveBackground(tmp.getId(), background.getBytes());

        return ResponseEntity.ok(null);
    }

    // The missing old-password check is on purpose: the security page (email + password) keeps
    // it, the personal-info page must not need it. null clears the field -- the client always
    // sends both fields, so an absent one means "clear this".
    public ResponseEntity<Void> updateDetails(@NonNull OsaApiUser user, @NonNull OsaApiDetailsUpdate details) {
        var tmp = new OsaApiUser(user);

        var gender = details.getGender();

        if (gender != null && !List.of("male", "female", "other")
                .contains(gender))
            return ResponseEntity.badRequest()
                    .header("description", "Unknown gender")
                    .build();

        var birthday = details.getBirthday();

        if (birthday != null && !birthday.matches("\\d{4}-\\d{2}-\\d{2}"))
            return ResponseEntity.badRequest()
                    .header("description", "Birthday is not yyyy-MM-dd")
                    .build();

        tmp.setGender(gender);
        tmp.setBirthday(birthday);

        userDao.save(tmp);

        return ResponseEntity.ok(null);
    }

    public ResponseEntity<Void> updateEmail(@NonNull OsaApiUser user, @NonNull OsaApiEmailUpdate emailUpdate) {
        var tmp = new OsaApiUser(user);

        if (!passwordEncoder.matches(emailUpdate.getOldPassword(), tmp.getPassword()))
            return ResponseEntity.status(401)
                    .header("description", "Entered old password does not match the old password.")
                    .build();

        var email = emailUpdate.getEmail();

        if (email == null || email.isBlank() || !email.contains("@"))
            return ResponseEntity.badRequest()
                    .header("description", "Email is invalid")
                    .build();

        tmp.setEmail(email);

        userDao.save(tmp);

        return ResponseEntity.ok(null);
    }

    public ResponseEntity<Void> updatePassword(@NonNull OsaApiUser user, @NonNull OsaApiPasswordUpdate passwordUpdate) {
        var tmp = new OsaApiUser(user);

        if (!passwordEncoder.matches(passwordUpdate.getOldPassword(), tmp.getPassword()))
            return ResponseEntity.status(401)
                    .header("description", "Entered old password does not match the old password.")
                    .build();

        // Matching against the stored hash answers "is the new password the same as the old one"
        // without ever keeping the plaintext around.
        if (passwordEncoder.matches(passwordUpdate.getNewPassword(), tmp.getPassword()))
            return ResponseEntity.status(401)
                    .header("description", "Old password matches new password")
                    .build();

        tmp.setPassword(passwordEncoder.encode(passwordUpdate.getNewPassword()));

        userDao.save(tmp);

        return ResponseEntity.ok(null);
    }

}
