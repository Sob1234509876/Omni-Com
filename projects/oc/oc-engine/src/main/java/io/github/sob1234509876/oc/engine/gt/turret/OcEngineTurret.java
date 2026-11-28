package io.github.sob1234509876.oc.engine.gt.turret;

import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.render.OcEngineTurretRender;
import lombok.Data;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.net.URL;
import java.util.Optional;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret}: the
 * type half of the turret pair. The attack range is derived from the bullet it fires
 * ({@code lifespan * speed}), so a turret needs no range field of its own.
 */
@Data
public class OcEngineTurret
        implements OcEngineApiTurret {

    @NonNull
    private String name;

    @NonNull
    private String description;

    private final long creationTime;

    @NonNull
    private Optional<@Nullable URL> texture = Optional.empty();

    @NonNull
    private OcEngineApiRender render = OcEngineTurretRender.getInstance();

    private int ticksPerAttack = 10;

    @NonNull
    private OcEngineBullet bullet;
}
