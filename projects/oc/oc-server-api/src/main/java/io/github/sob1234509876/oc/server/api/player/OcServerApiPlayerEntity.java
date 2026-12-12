package io.github.sob1234509876.oc.server.api.player;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

// The player entity snapshot behind GET /private/oc/player/entity: the entity's api id, the
// name of the dimension it stands in and its precise tile coordinates. The client uses it as
// the data source of the "jump the camera to my unit" button. A snapshot only — the live
// source of truth stays the engine instance.
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerApiPlayerEntity {

    public static final String ENTITY_ID_FIELD = "entityId";
    public static final String DIMENSION_FIELD = "dimension";
    public static final String X_FIELD = "x";
    public static final String Y_FIELD = "y";

    private long entityId;
    @NonNull
    private String dimension;
    private double x;
    private double y;

}
