package io.github.sob1234509876.oc.engine.gt.production;

import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilder;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.render.OcEngineBuilderRender;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.net.URL;
import java.util.Optional;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilder}:
 * the type half of the builder pair. {@code speed} is the work units the builder advances per tick;
 * a build completes when the accumulated work reaches {@link OcEngineBuildOrder#BUILD_WORK}.
 */
@Data
public class OcEngineBuilder
        implements OcEngineApiBuilder {

    @NonNull
    private String name;

    @NonNull
    private String description;

    private final long creationTime;

    @NonNull
    private Optional<@Nullable URL> texture = Optional.empty();

    @NonNull
    private OcEngineApiRender render = OcEngineBuilderRender.getInstance();

    @NonNull
    private NaturalNumber speed = Natural.ONE;

}
