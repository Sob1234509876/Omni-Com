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
// interception. splashDamage is the area share dealt around the impact point (zero = no splash)
// inside the splashRadius circle (zero radius disables the share even when the damage is set);
// both fields stay mutable so content plugins can raise them on a per-shell basis.
@Data
public class OcEngineBullet
        implements OcEngineApiBullet {

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private final long creationTime;

    private long lifespan = 20L;

    private double speed = 1d;

    // Collision radius in tiles: entity contact, building footprint checks and anti-bullet range
    // are all grown by this much (the bullet is a circle of this radius, not a zero-size segment).
    // Default 0.25; the test plugin's bullet types set it explicitly.
    private double size = 0.25d;

    @Nullable
    private URL texture = null;

    @NonNull
    private OcEngineApiRender render = OcEngineBulletRender.getInstance();

    @NonNull
    private OcGggIntegerNumber damage = OcEngineAmounts.ONE;

    @NonNull
    private OcGggIntegerNumber splashDamage = OcEngineAmounts.ZERO;

    private double splashRadius = 0d;

    @NonNull
    private OcGggIntegerNumber powerNeededToDestroy = OcEngineAmounts.ONE;

}
