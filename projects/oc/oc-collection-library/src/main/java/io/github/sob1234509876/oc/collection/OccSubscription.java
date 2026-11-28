package io.github.sob1234509876.oc.collection;

/**
 * A handle returned by one of the {@code subscribeOnXxx} registration methods. Closing it
 * unregisters the listener it was created for, after which the listener receives no further
 * events of that kind.
 *
 * <p>The handle is modeled after a reactive {@code Disposable}: every registration owns exactly
 * one handle and closing twice must be a no-op, so callers and listeners never have to guard
 * against double-release when cleaning up from inside a callback.
 */
public interface OccSubscription extends AutoCloseable {

    /**
     * Unregisters the listener this handle was created for. Idempotent: closing an already closed
     * handle does nothing instead of throwing, which keeps cleanup driven by listeners safe.
     */
    @Override
    void close();

    /**
     * @return whether {@link #close()} has already been called on this handle.
     */
    boolean isClosed();

}
