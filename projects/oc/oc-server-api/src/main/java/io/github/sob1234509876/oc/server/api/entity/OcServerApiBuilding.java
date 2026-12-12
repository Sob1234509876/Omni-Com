package io.github.sob1234509876.oc.server.api.entity;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.annotation.Id;

// A placed building. health and shield travel as decimal integer strings (parseable non-negative,
// possibly beyond long) because the quantities may exceed long; the server renders them off the
// engine's exact quantity values.
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerApiBuilding {

    public static final String ID_FIELD = "id";
    public static final String TYPE_NAME_FIELD = "typeName";
    public static final String DIMENSION_ID_FIELD = "dimensionId";
    public static final String X_FIELD = "x";
    public static final String Y_FIELD = "y";
    public static final String WIDTH_FIELD = "width";
    public static final String HEIGHT_FIELD = "height";
    public static final String HEALTH_FIELD = "health";
    public static final String SHIELD_FIELD = "shield";

    @Id
    private long id;
    @NonNull
    private String typeName;
    private long dimensionId;
    private long x;
    private long y;
    private int width;
    private int height;
    @NonNull
    private String health;
    @NonNull
    private String shield;

}
