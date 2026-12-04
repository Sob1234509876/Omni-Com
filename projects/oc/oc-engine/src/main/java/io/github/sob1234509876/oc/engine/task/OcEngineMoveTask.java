package io.github.sob1234509876.oc.engine.task;

import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NonNull;
import lombok.ToString;

/**
 * Walk an entity instance to a tile: the task is a state trigger that arms the entity's
 * {@code movementTarget} (the location's tile), and the movement system steers the entity to the
 * tile centre, clearing the target on arrival.
 */
@Getter
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class OcEngineMoveTask extends OcEngineAbstractTask {

    @NonNull
    private final OcEngineEntityInstance entity;

    /** The destination tile inside its dimension; the entity walks to the tile centre. */
    @NonNull
    private final OcEngineApiLocation target;

    public OcEngineMoveTask(@NonNull String issuer, long creationTick,
            @NonNull OcEngineEntityInstance entity, @NonNull OcEngineApiLocation target) {
        super(issuer, creationTick);
        this.entity = entity;
        this.target = target;
    }
}
