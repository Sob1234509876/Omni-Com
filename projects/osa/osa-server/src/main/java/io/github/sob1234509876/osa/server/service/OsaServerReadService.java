package io.github.sob1234509876.osa.server.service;

import io.github.sob1234509876.osa.api.OsaApiAvatarDao;
import io.github.sob1234509876.osa.api.OsaApiUser;
import io.github.sob1234509876.osa.api.OsaApiUserDao;
import io.github.sob1234509876.osa.server.dao.ftp.OsaServerFtpProfileResourceDao;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

@Data
@NoArgsConstructor
@RequiredArgsConstructor
@Service
public class OsaServerReadService {

    public static final int SEARCH_RESULT_LIMIT = 50;

    @NonNull
    private OsaApiUserDao userDao;

    @NonNull
    private OsaApiAvatarDao avatarDao;

    @NonNull
    private OsaServerFtpProfileResourceDao profileResourceDao;

    @NonNull
    private OsaServerUtilityService osaServerUtilityService;

    public ResponseEntity<@Nullable OsaApiUser> getProfile(long id) {
        var res = userDao.findById(id);

        if (res.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "User not found")
                    .build();

        var user = res.get();
        var tmp = new OsaApiUser(user);

        osaServerUtilityService.toSecureUser(tmp);

        return ResponseEntity.ok(tmp);
    }

    public ResponseEntity<@Nullable Resource> getAvatar(long id) {
        if (!avatarDao.existsById(id))
            return ResponseEntity.notFound()
                    .build();

        var res = avatarDao.findById(id);

        if (res.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "Avatar not found")
                    .build();

        var img = new ByteArrayResource(res.get()
                .getImage());

        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(img);
    }

    // An absent bio and an absent user both read as "no bio file", so one 404 text covers both.
    public ResponseEntity<@Nullable Resource> getBio(long id) {
        var res = profileResourceDao.findBio(id);

        if (res.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "Bio not found")
                    .build();

        var md = new ByteArrayResource(res.get()
                .getBytes(StandardCharsets.UTF_8));

        return ResponseEntity.ok()
                .contentType(new MediaType("text", "markdown", StandardCharsets.UTF_8))
                .body(md);
    }

    public ResponseEntity<@Nullable Resource> getBackground(long id) {
        var res = profileResourceDao.findBackground(id);

        if (res.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "Background not found")
                    .build();

        var img = new ByteArrayResource(res.get());

        return ResponseEntity.ok()
                .contentType(detectBackgroundMediaType(res.get()))
                .body(img);
    }

    // The upload contract accepts any "image/" content type but stores the raw bytes, so the
    // response type is sniffed back from the file header magic numbers; unknown headers fall
    // back to the generic stream type and the browser still renders the <img>.
    @NonNull
    private MediaType detectBackgroundMediaType(byte @NonNull [] data) {
        if (data.length >= 8 && (data[0] & 0xFF) == 0x89 && (data[1] & 0xFF) == 0x50 && (data[2] & 0xFF) == 0x4E && (data[3] & 0xFF) == 0x47)
            return MediaType.IMAGE_PNG;

        if (data.length >= 2 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8)
            return MediaType.IMAGE_JPEG;

        if (data.length >= 12 && (data[0] & 0xFF) == 0x52 && (data[1] & 0xFF) == 0x49 && (data[2] & 0xFF) == 0x46 && (data[3] & 0xFF) == 0x46
                && (data[8] & 0xFF) == 0x57 && (data[9] & 0xFF) == 0x45 && (data[10] & 0xFF) == 0x42 && (data[11] & 0xFF) == 0x50)
            return MediaType.parseMediaType("image/webp");

        return MediaType.APPLICATION_OCTET_STREAM;
    }

    // username is the OSA user id string: OSA logs in by id and the JWT subject carries the id,
    // so the principal's username always resolves back to the full user this way.
    public @NonNull Optional<@NonNull OsaApiUser> userById(@NonNull String usernameAsId) {
        long id;

        try {
            id = Long.parseLong(usernameAsId);
        } catch (@NonNull NumberFormatException e) {
            return Optional.empty();
        }

        return userDao.findById(id);
    }

    // username is the OSA user id string on both deployment chains (the merged OC filter and
    // the standalone OSA filter both authenticate with it as the UserDetails username), so
    // whoami resolves the caller through the same back lookup the private write endpoints use.
    public ResponseEntity<@Nullable OsaApiUser> whoami(@NonNull UserDetails user) {
        var full = userById(user.getUsername());

        if (full.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "User not found")
                    .build();

        var tmp = new OsaApiUser(full.get());

        osaServerUtilityService.toSecureUser(tmp);

        return ResponseEntity.ok(tmp);
    }

    public ResponseEntity<@Nullable OsaApiUser> whoamiById(long id) {
        var res = userDao.findById(id);

        if (res.isEmpty())
            return ResponseEntity.notFound()
                    .header("description", "User not found")
                    .build();

        var tmp = new OsaApiUser(res.get());

        osaServerUtilityService.toSecureUser(tmp);

        return ResponseEntity.ok(tmp);
    }

    public ResponseEntity<@NonNull List<@NonNull OsaApiUser>> searchByUsername(@NonNull String username) {
        var res = userDao.findByUsernameContaining(username, PageRequest.of(0, SEARCH_RESULT_LIMIT));

        for (var u : res)
            osaServerUtilityService.toSecureUser(u);

        return ResponseEntity.ok(res);
    }

}
