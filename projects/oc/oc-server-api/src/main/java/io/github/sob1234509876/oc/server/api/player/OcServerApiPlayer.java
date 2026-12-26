package io.github.sob1234509876.oc.server.api.player;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.data.annotation.Id;

// A player of the game, keyed by the OSA user id. The OSA user is the identity source: the id
// is copied from the JWT subject and never minted here, so this class is only the game-side
// extension of that user, never a standalone identity. Extensions carry no UserDetails - they
// are located by the OSA user id alone.
@Data
@NoArgsConstructor
public class OcServerApiPlayer {

    public static final String ID_FIELD = "id";
    public static final String JOIN_TIME_FIELD = "joinTime";
    public static final String CURRENT_DIMENSION_ID_FIELD = "currentDimensionId";
    public static final String BASE_SPAWNED_FIELD = "baseSpawned";
    public static final String ENTITY_ID_FIELD = "entityId";
    public static final String CREATIVE_FIELD = "creative";

    // The OSA user id of the player.
    @Id
    private long id;
    private long joinTime;
    @Nullable
    private Long currentDimensionId;
    // True once the opening base (player entity plus warehouse with supplies) was staged for
    // this player. A primitive, so a Mongo document written before the field existed reads back
    // false and pre-existing players still get their base on their next private read.
    private boolean baseSpawned;
    // The engine api id of this player's player entity; null until the opening base spawn ran.
    @Nullable
    private Long entityId;
    // The creative mode switch, and the ONLY one: there is no endpoint that flips it. The
    // server only reads this hand-edited boolean — grounding mints the avatar type it names and
    // every staged avatar check reconciles a live body to it, so flipping this field on the
    // stored document IS how creative mode is turned on and off. A primitive, so documents
    // written before the field existed read false (normal mode).
    private boolean creative;

}
