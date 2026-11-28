package io.github.sob1234509876.osa.client;

import io.github.sob1234509876.osa.api.OsaApiUser;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;

import java.util.List;

/**
 * Every endpoint of the osa-server contract (1.1a), grouped anonymous / public / private
 * exactly like the web client's auth.ts + profile.ts. Lifecycle methods mirror
 * {@link org.springframework.beans.factory.InitializingBean}/{@code DisposableBean} like
 * {@code FtpOperations}; the JWT state ({@link #setJwt}, {@link #clearJwt}) replaces the
 * FTP session.
 *
 * <p>All methods throw {@link io.github.sob1234509876.osa.client.exception.OsaClientError}
 * on non-2xx responses; the /private methods additionally throw
 * {@link IllegalStateException} when no token is set.
 */
public interface OsaOperations extends InitializingBean, DisposableBean {

    // ---------- anonymous ----------

    /**
     * Sends the verification code to the email; the code then feeds {@link #register}.
     *
     * @param email address to register, POSTed as the {@code email} form field
     */
    void registerEmail(@NonNull String email);

    /**
     * Verifies the email code and creates the user.
     *
     * @param email    address the code was sent to
     * @param code     verification code from {@link #registerEmail}
     * @param username desired username
     * @param password desired password
     * @return the server-generated user id (authorities always travel as an empty
     * string, the server overwrites them)
     */
    long register(@NonNull String email, @NonNull String code, @NonNull String username, @NonNull String password);

    /**
     * Exchanges id/password for a plain-text JWT and stores it, so every later /private
     * call sends it automatically.
     *
     * @param id       numeric user id
     * @param password account password
     * @return the raw JWT token (also retrievable via {@code getJwt()})
     */
    @NonNull
    String login(long id, @NonNull String password);

    // ---------- public ----------

    /**
     * The sanitized user of the id (password is a single space, authorities always
     * empty).
     *
     * @param id user id to look up
     * @return the sanitized profile, absent ids surface as {@code OsaClientError}
     */
    @NonNull
    OsaApiUser getProfile(long id);

    /**
     * The raw PNG bytes of the id's avatar.
     *
     * @param id user id whose avatar to download
     * @return the image bytes untouched
     */
    byte @NonNull [] getAvatar(long id);

    /**
     * Every user whose username starts with the given prefix.
     *
     * @param username username prefix to search for
     * @return the matching (possibly empty) user list
     */
    @NonNull
    List<@NonNull OsaApiUser> searchUsers(@NonNull String username);

    /**
     * The raw {@code /.well-known/jwks.json} document as text, for consumers that verify
     * the server's JWTs themselves.
     *
     * @return the JSON document, undecoded
     */
    @NonNull
    String getJwks();

    // ---------- private (JWT) ----------

    /**
     * The authenticated user of the stored token.
     *
     * @return the full profile behind the token
     * @throws IllegalStateException when no token is stored
     */
    @NonNull
    OsaApiUser whoami();

    /**
     * Plain-mode profile update: renames the account; the server requires
     * body.username/body.authorities on both modes, nothing else changes.
     *
     * @param username new username
     * @throws IllegalStateException when no token is stored
     */
    void updateProfile(@NonNull String username);

    /**
     * Sensitive-mode profile update (changeSensitiveField=true): renames and
     * additionally changes password/email; nullable arguments fall back to the same
     * empty strings the web client sends, email is skipped when blank.
     *
     * @param username    new username
     * @param oldPassword current password, required by the server to authorize the change
     * @param newPassword replacement password
     * @param email       replacement email, optional
     * @throws IllegalStateException when no token is stored
     */
    void updateProfileSensitive(@NonNull String username, @Nullable String oldPassword, @Nullable String newPassword, @Nullable String email);

    /**
     * Stores the image as the account's avatar, multipart part name "avatar".
     *
     * @param image PNG bytes to upload
     * @throws IllegalStateException when no token is stored
     */
    void uploadAvatar(byte @NonNull [] image);

    /**
     * Replaces the account's avatar, multipart part name "avatar".
     *
     * @param image PNG bytes of the replacement
     * @throws IllegalStateException when no token is stored
     */
    void updateAvatar(byte @NonNull [] image);

    /**
     * Deletes the account; the password travels as a query parameter because Tomcat
     * only parses POST bodies.
     *
     * @param password account password, confirming the deletion
     * @throws IllegalStateException when no token is stored
     */
    void deleteProfile(@NonNull String password);

    /**
     * Removes the account's avatar.
     *
     * @throws IllegalStateException when no token is stored
     */
    void deleteAvatar();

    // ---------- JWT state ----------

    /**
     * Injects an externally obtained token (e.g. restored from a client-side session),
     * so /private calls work without re-running {@link #login}.
     *
     * @param jwt raw token to store, null clears it
     */
    void setJwt(@Nullable String jwt);

    /**
     * Drops the stored token.
     */
    void clearJwt();
}
