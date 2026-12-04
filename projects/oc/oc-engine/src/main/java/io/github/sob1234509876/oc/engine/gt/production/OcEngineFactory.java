package io.github.sob1234509876.oc.engine.gt.production;

import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactory;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.render.OcEngineFactoryRender;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.net.URL;
import java.util.Optional;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactory}:
 * the type half of the factory pair. Batch size and speed multiplier drive the deterministic
 * progression math of the production system.
 */
@Data
public class OcEngineFactory
        implements OcEngineApiFactory {

    @NonNull
    private String name;

    @NonNull
    private String description;

    private final long creationTime;

    @NonNull
    private Optional<@Nullable URL> texture = Optional.empty();

    @NonNull
    private OcEngineApiRender render = OcEngineFactoryRender.getInstance();

    @NonNull
    private NaturalNumber batchSize = Natural.ONE;

    @NonNull
    private NaturalNumber speedMultiplier = Natural.ONE;

}
