package io.github.sob1234509876.oc.engine.task;

import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NonNull;
import lombok.ToString;

/**
 * Walk an entity instance to the double tile position {@code (targetX, targetY)}. The movement
 * system picks this up, plans a route with the deterministic A* finder and steers the entity until
 * it arrives.
 */
@Getter
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class OcEngineMoveTask extends OcEngineAbstractTask {

    @NonNull
    private final OcEngineEntityInstance entity;

    private final double targetX;

    private final double targetY;

    public OcEngineMoveTask(@NonNull String issuer, long creationTick,
            @NonNull OcEngineEntityInstance entity, double targetX, double targetY) {
        super(issuer, creationTick);
        this.entity = entity;
        this.targetX = targetX;
        this.targetY = targetY;
    }
}
