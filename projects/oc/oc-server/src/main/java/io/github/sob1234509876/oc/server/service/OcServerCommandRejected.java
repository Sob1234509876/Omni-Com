package io.github.sob1234509876.oc.server.service;

import lombok.Getter;
import lombok.NonNull;

/**
 * A command the engine service refused to translate or submit. {@code status} carries the HTTP
 * status the controller layer turns into the shared error contract (status code plus the
 * {@code description} header, never a JSON error body). The constructor is hand written because
 * the message belongs to the superclass while {@code status} is the subclass state.
 */
@Getter
public class OcServerCommandRejected extends RuntimeException {

    private final int status;

    public OcServerCommandRejected(int status, @NonNull String message) {
        super(message);
        this.status = status;
    }

    public static OcServerCommandRejected badRequest(@NonNull String message) {
        return new OcServerCommandRejected(400, message);
    }

    public static OcServerCommandRejected forbidden(@NonNull String message) {
        return new OcServerCommandRejected(403, message);
    }

    public static OcServerCommandRejected notFound(@NonNull String message) {
        return new OcServerCommandRejected(404, message);
    }

}
