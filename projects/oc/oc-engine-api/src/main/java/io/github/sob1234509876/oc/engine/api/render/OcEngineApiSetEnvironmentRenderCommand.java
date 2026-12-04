package io.github.sob1234509876.oc.engine.api.render;

import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.net.URL;
import java.util.Optional;

public interface OcEngineApiSetEnvironmentRenderCommand extends OcEngineApiRenderCommand {

    @Override
    @NonNull
    default String getType() {
        return "set-environment";
    }

    @NonNull
    Optional<@Nullable URL> getTexture();

    double getRotation();

    double getXDisplacement();

    double getYDisplacement();

    double getScale();

    double getTransparency();

}
