package io.github.sob1234509876.osc.client.exception;

import org.jetbrains.annotations.Nullable;

/**
 * HTTP failure of an OSC request. Carries the status code plus the server's {@code description}
 * response header -- the error contract shared with the web-client {@code ApiError}: business
 * errors travel in the description header next to the status code, never as a JSON error body.
 *
 * <p>When the description header is missing (framework-level {@code /error} JSON responses),
 * the client falls back to the body's {@code error} field, and when the request never reached
 * the server the status is 0 -- same semantics as the web-client request layer.
 */
public class OscClientError extends RuntimeException {

    private final int status;

    @Nullable
    private final String description;

    public OscClientError(int status, @Nullable String description) {
        super(description != null && !description.isEmpty() ? description : "OSC request failed with status " + status);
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
