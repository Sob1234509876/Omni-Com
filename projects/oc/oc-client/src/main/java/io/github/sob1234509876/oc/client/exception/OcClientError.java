package io.github.sob1234509876.oc.client.exception;

import org.jetbrains.annotations.Nullable;

/**
 * HTTP failure of an OC request. Carries the status code plus the server's {@code description}
 * response header -- the error contract shared with the game's web client: business errors
 * travel in the description header next to the status code, never as a JSON error body.
 *
 * <p>When the description header is missing (framework-level {@code /error} JSON responses),
 * the client falls back to the body's {@code error} field and finally to the HTTP status
 * phrase, so a null description only occurs when the error is constructed by hand; and when
 * the request never reached the server the status is 0.
 */
public class OcClientError extends RuntimeException {

    private final int status;

    @Nullable
    private final String description;

    public OcClientError(int status, @Nullable String description) {
        super(description != null && !description.isEmpty() ? description : "OC request failed with status " + status);
        this.status = status;
        this.description = description;
    }

    public int getStatus() {
        return status;
    }

    /**
     * @return the server description (may be {@code null} when neither the header nor the
     * {@code /error} fallback produced text).
     */
    @Nullable
    public String getDescription() {
        return description;
    }

}
