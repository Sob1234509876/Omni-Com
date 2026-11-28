package io.github.sob1234509876.oc.engine.gt.turret;


import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.NonNull;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBulletInstance}:
 * the anti projectile battery instance. This type has no {@code Api} infix in the API itself, so the
 * implementation mirrors that name exactly.
 */
@Data
public class OcEngineAntiBulletInstance
        implements io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBulletInstance {

    @NonNull
    private final String id;

    @NonNull
    private final OcEngineAntiBullet type;

    @NonNull
    private NaturalNumber currentPower;

    /**
     * Creates an instance without the type deep copy; prefer the factory in the root package, which
     * fills the current power from the type.
     */
    public OcEngineAntiBulletInstance(@NonNull String id, @NonNull OcEngineAntiBullet type) {
        this.id = id;
        this.type = type;
        this.currentPower = OcEngineAmounts.natural(type.getMaxPower());
    }
}
