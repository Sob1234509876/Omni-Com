package io.github.sob1234509876.oc.server.api.player;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.data.annotation.Id;

/**
 * A player of the game, keyed by the OSA user id.
 */
@Data
@NoArgsConstructor
public class OcApiPlayer {

    public static final String ID_FIELD = "id";
    public static final String JOIN_TIME_FIELD = "joinTime";
    public static final String CURRENT_DIMENSION_ID_FIELD = "currentDimensionId";

    /**
     * The OSA user id of the player.
     */
    @Id
    private long id;
    private long joinTime;
    @Nullable
    private Long currentDimensionId;

}
