package io.github.sob1234509876.oc.plugin.test.render;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiSetEnvironmentRenderCommand;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.net.URL;
import java.util.Optional;

// The tank's set-environment step: swings the turret sprite layer by the live rotation the
// combat system wrote onto the turret instance. The texture travels by name (the test content
// has no real texture asset), so getTexture() stays empty while the name rides along for the
// client to key on; displacement, scale and transparency stay at the neutral defaults.
@Getter
@EqualsAndHashCode
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class OcTestSetEnvironmentRenderCommand
        implements OcEngineApiSetEnvironmentRenderCommand {

    @NonNull
    private final String textureName;

    private final double rotation;

    @NonNull
    public static OcTestSetEnvironmentRenderCommand of(@NonNull String textureName,
            double rotation) {
        return new OcTestSetEnvironmentRenderCommand(textureName, rotation);
    }

    // The command contract names the sprite it operates on — the turret layer here.
    @Override
    @NonNull
    public String getSprite() {
        return textureName;
    }

    // No real asset behind the test content, so the URL form of the texture stays absent.
    @Override
    public @NonNull Optional<URL> getTexture() {
        return Optional.empty();
    }

    @Override
    public double getRotation() {
        return rotation;
    }

    @Override
    public double getXDisplacement() {
        return 0d;
    }

    @Override
    public double getYDisplacement() {
        return 0d;
    }

    @Override
    public double getScale() {
        return 1d;
    }

    @Override
    public double getTransparency() {
        return 0d;
    }
}
