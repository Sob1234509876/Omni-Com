package io.github.sob1234509876.oc.engine.gt.turret;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.NonNull;

// Implementation of OcEngineAntiBulletInstance: the anti projectile battery instance. This type
// has no Api infix in the API itself, so the implementation mirrors that name exactly; the
// implemented interface is spelled out fully qualified because importing it would collide with
// this file's own class name.
@Data
public class OcEngineAntiBulletInstance
        implements io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBulletInstance {

    @NonNull
    private final String id;

    @NonNull
    private final OcEngineAntiBullet type;

    @NonNull
    private OcGggIntegerNumber currentPower;

    // Creates an instance without the type deep copy; prefer the factory in the root package,
    // which fills the current power from the type.
    public OcEngineAntiBulletInstance(@NonNull String id, @NonNull OcEngineAntiBullet type) {
        this.id = id;
        this.type = type;
        this.currentPower = OcEngineAmounts.natural(type.getMaxPower());
    }
}
