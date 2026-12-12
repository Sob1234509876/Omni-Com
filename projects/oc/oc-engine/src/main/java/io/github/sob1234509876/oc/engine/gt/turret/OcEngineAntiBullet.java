package io.github.sob1234509876.oc.engine.gt.turret;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.render.OcEngineAntiBulletRender;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.net.URL;

// Implementation of OcEngineAntiBullet: the anti projectile battery type. This type has no Api
// infix in the API itself, so the implementation mirrors that name exactly; the implemented
// interface is spelled out fully qualified because importing it would collide with this file's
// own class name.
@Data
public class OcEngineAntiBullet
        implements io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBullet {

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private final long creationTime;

    private double range = 5d;

    @Nullable
    private URL texture = null;

    @NonNull
    private OcEngineApiRender render = OcEngineAntiBulletRender.getInstance();

    @NonNull
    private OcGggIntegerNumber maxPower = OcEngineAmounts.ONE;

    @NonNull
    private OcGggIntegerNumber powerRegenerateRate = OcEngineAmounts.ZERO;

}
