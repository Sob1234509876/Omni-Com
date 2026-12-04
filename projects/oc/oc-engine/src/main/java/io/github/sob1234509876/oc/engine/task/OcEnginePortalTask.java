package io.github.sob1234509876.oc.engine.task;

import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NonNull;
import lombok.ToString;

/**
 * Send an entity through the portal. The portal system validates the entity's tags against the
 * portal's white/black lists, pays the flow budget and moves the entity to the portal destination's
 * dimension and tile.
 */
@Getter
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class OcEnginePortalTask extends OcEngineAbstractTask {

    @NonNull
    private final OcEnginePortalInstance portalInstance;

    @NonNull
    private final OcEngineEntityInstance entityInstance;

    // Hand-written because Lombok cannot generate a constructor that delegates to super(...).
    public OcEnginePortalTask(@NonNull String issuer, long creationTick,
            @NonNull OcEnginePortalInstance portalInstance,
            @NonNull OcEngineEntityInstance entityInstance) {
        super(issuer, creationTick);
        this.portalInstance = portalInstance;
        this.entityInstance = entityInstance;
    }
}
