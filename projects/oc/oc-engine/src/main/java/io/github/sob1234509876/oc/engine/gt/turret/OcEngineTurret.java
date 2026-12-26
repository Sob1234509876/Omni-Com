package io.github.sob1234509876.oc.engine.gt.turret;

import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.render.OcEngineTurretRender;
import lombok.Data;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.net.URL;

// Implementation of OcEngineApiTurret: the type half of the turret pair. The attack range
// defaults to the bullet's reach (lifespan * speed); a positive range field overrides it.
@Data
public class OcEngineTurret
        implements OcEngineApiTurret {

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private final long creationTime;

    @Nullable
    private URL texture = null;

    @NonNull
    private OcEngineApiRender render = OcEngineTurretRender.getInstance();

    private int ticksPerAttack = 10;

    // Turning rate of the barrel in circles per tick (1.0 = a full 360 degree turn in one
    // tick): the default snaps onto any target inside the tick (the historical behaviour), a
    // smaller value tracks targets over time via OcEngineMovementSystem.rotateToward.
    private double rotationSpeed = 1d;
    // Attack range in tiles; 0 = derive it from the bullet (see OcEngineApiTurret#getRange).
    private double range;

    @NonNull
    private OcEngineBullet bullet;
}
