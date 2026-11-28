package io.github.sob1234509876.oc.engine.gt.turret;

import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiBullet;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.render.OcEngineBulletRender;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.net.URL;
import java.util.Optional;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiBullet}: the
 * type half of the bullet pair. {@code lifespan} counts ticks of flight, {@code speed} is tiles per
 * tick; the power needed to destroy is what an anti bullet spends per interception.
 */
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

    @NonNull
    private Optional<@Nullable URL> texture = Optional.empty();

    @NonNull
    private OcEngineApiRender render = OcEngineBulletRender.getInstance();

    @NonNull
    private NaturalNumber damage = Natural.ONE;

    @NonNull
    private NaturalNumber powerNeededToDestroy = Natural.ONE;

}
