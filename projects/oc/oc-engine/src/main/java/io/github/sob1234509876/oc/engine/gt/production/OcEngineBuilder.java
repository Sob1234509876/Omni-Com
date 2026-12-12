package io.github.sob1234509876.oc.engine.gt.production;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilder;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.render.OcEngineBuilderRender;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.net.URL;

// Implementation of OcEngineApiBuilder: the type half of the builder pair. speed is the work
// units the builder advances per tick; a build completes when the accumulated work reaches
// OcEngineBuildOrder#BUILD_WORK.
@Data
public class OcEngineBuilder
        implements OcEngineApiBuilder {

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private final long creationTime;

    @Nullable
    private URL texture = null;

    @NonNull
    private OcEngineApiRender render = OcEngineBuilderRender.getInstance();

    @NonNull
    private OcGggIntegerNumber speed = OcEngineAmounts.ONE;

}
