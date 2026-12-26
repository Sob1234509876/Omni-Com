package io.github.sob1234509876.oc.server.api.entity;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.data.annotation.Id;

// The persistence document of one PLACED portal (a gate the player built — a world object on its
// dimension's placed list, not a component of an entity or a building). One document per gate in
// the ocServerApiPortal collection; everything the server needs to stand the gate back up after a
// restart rides on it: the type's registry name, the dimension and anchor tile (the footprint's
// top-left corner), the destination link and the exact flow budget.
//
// flow is the exact decimal integer string of the live budget — unlike the wire payload
// (OcServerApiPortal), which quantizes it to the wire step. The destination slots are null on an
// unpaired gate (it waits for the next built gate; the restore puts it back into the pairing
// queue). The id is the component instance api id at save time: instance ids re-mint on every
// restart, so a restored gate answers under a fresh id and this document is replaced.
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerApiPortalDoc {

    public static final String ID_FIELD = "id";
    public static final String TYPE_NAME_FIELD = "typeName";
    public static final String DIMENSION_ID_FIELD = "dimensionId";
    public static final String X_FIELD = "x";
    public static final String Y_FIELD = "y";
    public static final String DESTINATION_DIMENSION_ID_FIELD = "destinationDimensionId";
    public static final String DESTINATION_X_FIELD = "destinationX";
    public static final String DESTINATION_Y_FIELD = "destinationY";
    public static final String FLOW_FIELD = "flow";

    @Id
    private long id;
    @NonNull
    private String typeName;
    private long dimensionId;
    private long x;
    private long y;
    // The three destination slots travel together; all null while the gate is unpaired.
    @Nullable
    private Long destinationDimensionId;
    @Nullable
    private Long destinationX;
    @Nullable
    private Long destinationY;
    // The exact decimal integer string of the live flow budget.
    @NonNull
    private String flow;

}
