package io.github.sob1234509876.oc.engine.gt.production;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactory;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.render.OcEngineFactoryRender;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.net.URL;

// Implementation of OcEngineApiFactory: the type half of the factory pair. Batch size and speed
// multiplier drive the deterministic progression math of the production system.
@Data
public class OcEngineFactory
        implements OcEngineApiFactory {

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private final long creationTime;

    @Nullable
    private URL texture = null;

    @NonNull
    private OcEngineApiRender render = OcEngineFactoryRender.getInstance();

    @NonNull
    private OcGggIntegerNumber batchSize = OcEngineAmounts.ONE;

    @NonNull
    private OcGggIntegerNumber speedMultiplier = OcEngineAmounts.ONE;

    // Advance stride in ticks: the order progress system advances this factory's current order
    // every Nth tick (content slowness knob — integer quantities cannot express fractional
    // multipliers, so a production-rate ÷3 is a stride of 3). Default 1 = advance every tick.
    private int tickStride = 1;


}
