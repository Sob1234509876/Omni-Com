package io.github.sob1234509876.oc.engine.task;

import io.github.sob1234509876.oc.engine.gt.OcEngineCarrierInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NonNull;
import lombok.ToString;

import java.util.List;

/**
 * Load the listed entity instances into the carrier. The logistic system checks the carrier's tag
 * white/black lists and its remaining space, removes the entities from their chunks and increases
 * the used space.
 */
@Getter
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class OcEngineLoadTask extends OcEngineAbstractTask {

    @NonNull
    private final OcEngineCarrierInstance carrierInstance;

    @NonNull
    private final List<@NonNull OcEngineEntityInstance> entities;

    public OcEngineLoadTask(@NonNull String issuer, long creationTick,
            @NonNull OcEngineCarrierInstance carrierInstance,
            @NonNull List<@NonNull OcEngineEntityInstance> entities) {
        super(issuer, creationTick);
        this.carrierInstance = carrierInstance;
        this.entities = entities;
    }
}
