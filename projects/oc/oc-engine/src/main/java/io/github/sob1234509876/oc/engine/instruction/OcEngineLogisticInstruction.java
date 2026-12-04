package io.github.sob1234509876.oc.engine.instruction;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.instruction.OcEngineApiInstructionMode;
import io.github.sob1234509876.oc.engine.api.instruction.OcEngineApiLogisticInstruction;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemTag;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;

/**
 * Implementation of {@link OcEngineApiLogisticInstruction}: a standing logistics strategy the
 * engine's instruction system evaluates once per tick. The name doubles as the registry key and the
 * cancellation handle; the white/black lists filter by item tag name (an empty white list allows
 * every item). The lifecycle defaults to unlimited rounds without rate limiting; the full
 * constructor sets {@code loops} (0 = infinite) and {@code intervalTicks} (0 = no throttle).
 */
@Data
public class OcEngineLogisticInstruction implements OcEngineApiLogisticInstruction {

    @NonNull
    private final String name;

    @NonNull
    private final OcEngineInventoryInstance source;

    @NonNull
    private final OcEngineInventoryInstance target;

    @NonNull
    private final NaturalNumber amount;

    @NonNull
    private final OcEngineApiInstructionMode mode;

    /** 0 = unlimited rounds; otherwise the instruction unregisters after this many completed ones. */
    private final int loops;

    /** Minimum tick distance between two actual dispatches; 0 = no rate limit. */
    private final long intervalTicks;

    @NonNull
    @EqualsAndHashCode.Exclude
    private OccObservableList<@NonNull OcEngineApiItemTag> entityWhiteList = Occ.list();

    @NonNull
    @EqualsAndHashCode.Exclude
    private OccObservableList<@NonNull OcEngineApiItemTag> entityBlackList = Occ.list();

    /** Default lifecycle: unlimited rounds, no rate limit (see the API contract). */
    public OcEngineLogisticInstruction(@NonNull String name,
            @NonNull OcEngineInventoryInstance source, @NonNull OcEngineInventoryInstance target,
            @NonNull NaturalNumber amount, @NonNull OcEngineApiInstructionMode mode) {
        this(name, source, target, amount, mode, 0, 0L);
    }

    // Hand-written because Lombok cannot generate a delegating constructor overload.
    public OcEngineLogisticInstruction(@NonNull String name,
            @NonNull OcEngineInventoryInstance source, @NonNull OcEngineInventoryInstance target,
            @NonNull NaturalNumber amount, @NonNull OcEngineApiInstructionMode mode,
            int loops, long intervalTicks) {
        this.name = name;
        this.source = source;
        this.target = target;
        this.amount = amount;
        this.mode = mode;
        this.loops = loops;
        this.intervalTicks = intervalTicks;
    }

}
