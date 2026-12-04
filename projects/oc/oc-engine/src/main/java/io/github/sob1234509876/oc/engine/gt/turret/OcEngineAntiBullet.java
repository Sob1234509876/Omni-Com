package io.github.sob1234509876.oc.engine.gt.turret;


import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.render.OcEngineAntiBulletRender;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.net.URL;
import java.util.Optional;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBullet}: the
 * anti projectile battery type. This type has no {@code Api} infix in the API itself, so the
 * implementation mirrors that name exactly.
 */
@Data
public class OcEngineAntiBullet
        implements io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBullet {

    @NonNull
    private String name;

    @NonNull
    private String description;

    private final long creationTime;

    private double range = 5d;

    @NonNull
    private Optional<@Nullable URL> texture = Optional.empty();

    @NonNull
    private OcEngineApiRender render = OcEngineAntiBulletRender.getInstance();

    @NonNull
    private NaturalNumber maxPower = Natural.ONE;

    @NonNull
    private NaturalNumber powerRegenerateRate = Natural.ZERO;

}
