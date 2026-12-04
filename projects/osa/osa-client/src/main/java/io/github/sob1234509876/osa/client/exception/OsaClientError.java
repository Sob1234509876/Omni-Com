package io.github.sob1234509876.osa.client.exception;

import lombok.Getter;
import org.jetbrains.annotations.Nullable;

// The shared HTTP error contract of the osa family, ported from web-client
// client.ts ApiError: a failing response is a status code plus the text of the
// `description` response header. OsaTemplate fills in the /error JSON "error" field
// and finally the HTTP status phrase when the header is missing, so a null description
// only occurs when the error is constructed by hand.

/**
 * The shared HTTP error contract of the osa family, ported from web-client
 * {@code client.ts ApiError}: a failing response is a status code plus the text of the
 * {@code description} response header. {@code OsaTemplate} fills the description with
 * the /error JSON {@code error} field and finally the HTTP status phrase when the
 * header is missing, so a null description only occurs when the error is constructed by
 * hand.
 */
@Getter
public class OsaClientError extends RuntimeException {

    /** The HTTP status code of the failed response. */
    private final int status;

    /** Server-provided failure text; null when every fallback came up empty. */
    @Nullable
    private final String description;

    /**
     * @param status      HTTP status code of the failed response
     * @param description server description; the message falls back to
     *                    {@code "HTTP <status>"} when blank
     */
    // Hand-written: derives the message and calls super(...) -- Lombok cannot generate that.
    public OsaClientError(int status, @Nullable String description) {
        super(description == null || description.isEmpty() ? "HTTP " + status : description);
        this.status = status;
        this.description = description;
    }
}
