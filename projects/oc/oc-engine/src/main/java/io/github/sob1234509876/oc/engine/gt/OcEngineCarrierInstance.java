package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiCarrierInstance;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.ToString;
import org.jetbrains.annotations.Nullable;

// Implementation of OcEngineApiCarrierInstance: the live half of the carrier pair. The engine
// stores which entity or building instance owns this carrier so unload operations know where to
// drop the cargo; the owner reference is excluded from value identity.
//
// The generated constructor takes only the identity fields without the type deep copy; prefer the
// factory in the root package, which fills used space and the owner link from the type.
@Data
@RequiredArgsConstructor
public class OcEngineCarrierInstance
        implements OcEngineApiCarrierInstance {

    @NonNull
    private final String id;

    @NonNull
    private final OcEngineCarrier type;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiEntityInstance> entities = Occ.list();

    // Sum of the passengers' type crewSize weights (the generic entity size does not count).
    @NonNull
    private OcGggIntegerNumber usedSpace = OcEngineAmounts.ZERO;

    // Owner entity or building instance (Object covers both); excluded from identity.
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Nullable
    private Object owner;
}
