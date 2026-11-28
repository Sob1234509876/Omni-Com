package io.github.sob1234509876.oc.collection;

/**
 * Package-private {@link OccSubscription} handle bound to one listener registration. The
 * unsubscriber removes exactly the listener instance the handle was created for, so two
 * registrations of the same listener instance still get independent handles; closing one
 * does not unregister the other.
 */
final class DefaultOccSubscription implements OccSubscription {

    private final Runnable unsubscriber;
    private boolean closed;

    DefaultOccSubscription(Runnable unsubscriber) {
        this.unsubscriber = unsubscriber;
    }

    @Override
    public void close() {
        // Idempotency is the contract: a listener that closes its own handle from inside a
        // callback (re-entrant dispatch) must not fail, and a double-release must not run
        // the unsubscriber twice.
        if (closed) {
            return;
        }
        closed = true;
        unsubscriber.run();
    }

    @Override
    public boolean isClosed() {
        return closed;
    }

}
