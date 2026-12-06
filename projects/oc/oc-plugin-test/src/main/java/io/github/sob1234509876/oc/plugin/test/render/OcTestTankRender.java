package io.github.sob1234509876.oc.plugin.test.render;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRenderCommand;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRenderInstruction;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

// The tank's plugin written render: unlike the soldier's frame script it reads the payload's
// live turret state, so the turret actually reaches the screen — the main render names hull
// and turret sprites, and a set-environment command in front carries the turret instance's
// rotation (written by the combat system's aiming) plus the turret texture name. Stateless,
// one shared instance per kind like every engine render.
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class OcTestTankRender implements OcEngineApiRender {

    public static final String HULL_SPRITE = "tank-hull";

    public static final String TURRET_SPRITE = "tank-turret";

    private static final OcTestTankRender INSTANCE = new OcTestTankRender();

    @NonNull
    public static OcTestTankRender getInstance() {
        return INSTANCE;
    }

    // The payload is the tank entity instance from the snapshot; a foreign payload still
    // renders, with the turret parked at rotation zero. The tank's position rides the payload
    // too (the instance's live location), so the render reads everything off it.
    @Override
    public @NonNull OcEngineApiRenderInstruction getInstruction(@Nullable Object payload) {
        double turretRotation = 0d;
        if (payload instanceof OcEngineEntityInstance entity) {
            if (!entity.getTurrets().isEmpty()) {
                turretRotation = entity.getTurrets().get(0).getRotation();
            }
        }
        List<OcEngineApiRenderCommand> before = List.of(
                OcTestSetEnvironmentRenderCommand.of(TURRET_SPRITE, turretRotation));
        return OcTestTankInstruction.of(List.of(HULL_SPRITE, TURRET_SPRITE), before, List.of(), 1);
    }
}
