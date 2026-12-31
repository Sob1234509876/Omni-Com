package io.github.sob1234509876.oc.server.api.entity;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

// One live bullet in flight, as the per-tick bullets websocket frame carries it. Bullets are
// transient simulation state: they are never persisted and never appear as OcServerApiEntity
// rows or in a chunk view. The row is the absolute tick state (position, facing, type's speed)
// so the client can dead-reckon between the 10 Hz frames instead of stepping once per frame.
// The id is the shared numeric api id: bullets mint engine instance ids from the same counter
// as entities, so a bullet id never collides with an entity id.
@Data
@NoArgsConstructor
public class OcServerApiBullet {

    public static final String ID_FIELD = "id";
    public static final String TYPE_NAME_FIELD = "typeName";
    public static final String DIMENSION_ID_FIELD = "dimensionId";
    public static final String X_FIELD = "x";
    public static final String Y_FIELD = "y";
    public static final String ROTATION_FIELD = "rotation";
    public static final String SPEED_FIELD = "speed";
    public static final String TEAM_FIELD = "team";

    private long id;
    @NonNull
    private String typeName;
    private long dimensionId;
    private double x;
    private double y;
    private double rotation;
    // The bullet type's flight speed in tiles per tick: the client's dead-reckoning step.
    private double speed;
    // The shooter camp (registry team key), for the client's fallback colour and future effects.
    @NonNull
    private String team;

}
