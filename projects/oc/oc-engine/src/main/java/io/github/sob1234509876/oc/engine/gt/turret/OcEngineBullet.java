package io.github.sob1234509876.oc.engine.gt.turret;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiBullet;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.render.OcEngineBulletRender;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.net.URL;

// Implementation of OcEngineApiBullet: the type half of the bullet pair. lifespan counts ticks of
// flight, speed is tiles per tick; the power needed to destroy is what an anti bullet spends per
// interception.
@Data
public class OcEngineBullet
        implements OcEngineApiBullet {

    @NonNull
    private String name;

    @NonNull
    private String description;

    private final long creationTime;

    private long lifespan = 20L;

    private double speed = 1d;

    @Nullable
    private URL texture = null;

    @NonNull
    private OcEngineApiRender render = OcEngineBulletRender.getInstance();

    @NonNull
    private OcGggIntegerNumber damage = OcEngineAmounts.ONE;

    @NonNull
    private OcGggIntegerNumber powerNeededToDestroy = OcEngineAmounts.ONE;

}
