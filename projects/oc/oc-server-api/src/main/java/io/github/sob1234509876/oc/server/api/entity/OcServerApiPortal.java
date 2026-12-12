package io.github.sob1234509876.oc.server.api.entity;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;

// A placed portal of the world: the gate stands on its anchor tile (the footprint's top-left
// corner of a 2x2 patch) and carries at most one destination — the tile a traveller re-appears
// on (the other gate's anchor). x/y and the destination slots are tile integers; the destination
// fields are null while the gate is unlinked (the portal system then skips it). Portals are
// exposed through the chunk view (they are world objects like buildings) and through the
// portal-update websocket frames that follow their placement and destination changes.
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerApiPortal {

    public static final String ID_FIELD = "id";
    public static final String TYPE_NAME_FIELD = "typeName";
    public static final String DIMENSION_ID_FIELD = "dimensionId";
    public static final String X_FIELD = "x";
    public static final String Y_FIELD = "y";
    public static final String DESTINATION_DIMENSION_ID_FIELD = "destinationDimensionId";
    public static final String DESTINATION_X_FIELD = "destinationX";
    public static final String DESTINATION_Y_FIELD = "destinationY";

    // The component instance id — the PORTAL command's componentId slot.
    private long id;
    @NonNull
    private String typeName;
    private long dimensionId;
    private long x;
    private long y;
    @Nullable
    private Long destinationDimensionId;
    @Nullable
    private Long destinationX;
    @Nullable
    private Long destinationY;

}
