package io.github.sob1234509876.osa.server.service;

import io.github.sob1234509876.osa.api.OsaApiAvatarDao;
import io.github.sob1234509876.osa.api.OsaApiUser;
import io.github.sob1234509876.osa.api.OsaApiUserDao;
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
