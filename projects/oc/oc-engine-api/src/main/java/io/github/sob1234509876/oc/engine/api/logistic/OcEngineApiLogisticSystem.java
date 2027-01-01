package io.github.sob1234509876.oc.engine.api.logistic;

import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import lombok.NonNull;

/**
 * A standing logistics system: a pure description of one logistics policy that publishes orders.
 * It is not a world instance and inherits no type/instance contract — it has no position, chunk or
 * lifecycle of its own; the engine/server keeps it in the logistic system registry.
 *
 * <p>Lifecycle: the client creates, updates, enables/disables and deletes the description. When an
 * order it published fails, the system is disabled; whether to delete it is left to the client.
 * Listeners registered for the system's triggers must not outlive the description they were made
 * for: a listener records the {@link #getContentVersion()} it was created against and removes
 * itself once the registry entry is gone, the system is disabled, the trigger it watched is no
 * longer described, or the version no longer matches.</p>
 */
public interface OcEngineApiLogisticSystem {

    /** When this logistic system was created. */
    long getCreationTime();

    /**
     * Whether the system is enabled. An order failure sets this to {@code false}; the removal
     * decision stays with the client.
     */
    boolean isEnabled();

    /**
     * Version of this system's current description, bumped whenever the description changes. A
     * listener captures the version it was registered against and can tell whether it has become
     * obsolete (and should remove itself) by comparing it with the current value.
     */
    long getContentVersion();

    /**
     * Builds the order this system currently wants to publish. The caller publishes the returned
     * order on the system's behalf; a failure of that order disables the system.
     */
    @NonNull
    OcEngineApiOrder createOrder();

}
