package io.github.sob1234509876.oc.engine.task;

import io.github.sob1234509876.oc.engine.gt.OcEngineCarrierInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NonNull;
import lombok.ToString;

import java.util.List;

/**
 * Unload the listed entity instances from the carrier. The logistic system places them at the
 * carrier owner's position inside the owner's chunk and decreases the used space.
 */
@Getter
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class OcEngineUnloadTask extends OcEngineAbstractTask {

    @NonNull
    private final OcEngineCarrierInstance carrierInstance;

    @NonNull
    private final List<@NonNull OcEngineEntityInstance> entities;

    public OcEngineUnloadTask(@NonNull String issuer, long creationTick,
            @NonNull OcEngineCarrierInstance carrierInstance,
            @NonNull List<@NonNull OcEngineEntityInstance> entities) {
        super(issuer, creationTick);
        this.carrierInstance = carrierInstance;
        this.entities = entities;
    }
}
