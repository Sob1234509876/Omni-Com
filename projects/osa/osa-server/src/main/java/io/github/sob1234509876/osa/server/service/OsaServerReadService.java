package io.github.sob1234509876.osa.server.service;

import io.github.sob1234509876.osa.api.OsaApiAvatarDao;
import io.github.sob1234509876.osa.api.OsaApiUser;
import io.github.sob1234509876.osa.api.OsaApiUserDao;
import jakarta.servlet.http.HttpServletRequest;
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

    // The single-process merged deployment: the OC JwtFilter leaves the JWT subject (the OSA
    // user id string) in this request attribute, and /private/osa/whoami reads it back when the
    // principal carries no OSA identity. The name is a duplicated literal on the OC side - no
    // cross-module dependency.
    public static final String SUBJECT_ATTRIBUTE = "osa.jwt.subject";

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

    // Resolves the caller's OSA user id for the private write endpoints, same two forms as
    // whoami: the principal's username carries the id, or the principal is absent entirely
    // (the merged single-process chain authenticates with the OC player extension, which is
    // not a UserDetails, so @AuthenticationPrincipal injects null) and the JWT subject
    // request attribute stands in. Empty means no OSA identity at all on the request.
    public @NonNull Optional<@NonNull String> currentUserId(@Nullable UserDetails user, @NonNull HttpServletRequest request) {
        var subject = user != null ? user.getUsername() : (String) request.getAttribute(SUBJECT_ATTRIBUTE);

        return Optional.ofNullable(subject);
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

    // Two forms: the principal either is the full OSA user (standalone chain) or only satisfies
    // UserDetails (merged chain, the OC player extension whose username is the id string) -- and
    // it can be absent entirely, in which case the JWT subject attribute falls back to whoamiById.
    public ResponseEntity<@Nullable OsaApiUser> whoami(@Nullable UserDetails user, @NonNull HttpServletRequest request) {
        if (user instanceof OsaApiUser u) {
            var tmp = new OsaApiUser(u);

            osaServerUtilityService.toSecureUser(tmp);

            return ResponseEntity.ok(tmp);
        }

        var subject = user != null ? user.getUsername() : (String) request.getAttribute(SUBJECT_ATTRIBUTE);

        if (subject == null)
            return ResponseEntity.status(401)
                    .header("description", "No OSA identity on the request")
                    .build();

        long id;

        try {
            id = Long.parseLong(subject);
        } catch (@NonNull NumberFormatException e) {
            return ResponseEntity.notFound()
                    .header("description", "User not found")
                    .build();
        }

        return whoamiById(id);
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
