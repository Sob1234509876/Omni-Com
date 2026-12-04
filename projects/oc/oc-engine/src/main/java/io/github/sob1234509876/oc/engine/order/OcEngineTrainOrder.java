package io.github.sob1234509876.oc.engine.order;

import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiTrainOrder;
import io.github.sob1234509876.oc.googology.Natural;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

/**
 * Implementation of {@link OcEngineApiTrainOrder}: the unit type to materialise plus the optional
 * rally point. Total work defaults to one work unit — with the factory batch capacity of at least
 * one the unit trains in a single tick; callers pass a larger total work for real training times.
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OcEngineTrainOrder extends OcEngineOrder implements OcEngineApiTrainOrder {

    @NonNull
    private final OcEngineApiEntity unit;

    @Nullable
    private final OcEngineApiLocation rally;

    public OcEngineTrainOrder(@NonNull String issuer, @NonNull OcEngineApiEntity unit,
            @Nullable OcEngineApiLocation rally) {
        this(issuer, Natural.ONE, 0L, unit, rally);
    }

    public OcEngineTrainOrder(@NonNull String issuer, @NonNull Natural totalWork,
            long timeoutTicks, @NonNull OcEngineApiEntity unit,
            @Nullable OcEngineApiLocation rally) {
        super(issuer, totalWork, timeoutTicks);
        this.unit = unit;
        this.rally = rally;
    }

}
