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
import lombok.RequiredArgsConstructor;

/**
 * Implementation of {@link OcEngineApiLogisticInstruction}: a standing logistics strategy the
 * engine's instruction system evaluates once per tick. The name doubles as the registry key and the
 * cancellation handle; the white/black lists filter by item tag name (an empty white list allows
 * every item).
 */
@Data
@RequiredArgsConstructor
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

    @NonNull
    @EqualsAndHashCode.Exclude
    private OccObservableList<@NonNull OcEngineApiItemTag> entityWhiteList = Occ.list();

    @NonNull
    @EqualsAndHashCode.Exclude
    private OccObservableList<@NonNull OcEngineApiItemTag> entityBlackList = Occ.list();
}
