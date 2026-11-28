package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiCarrierInstance;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;
import org.jetbrains.annotations.Nullable;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.OcEngineApiCarrierInstance}:
 * the live half of the carrier pair. The engine stores which entity or building instance owns this
 * carrier so unload operations know where to drop the cargo; the owner reference is excluded from
 * value identity.
 */
@Data
public class OcEngineCarrierInstance
        implements OcEngineApiCarrierInstance {

    @NonNull
    private final String id;

    @NonNull
    private final OcEngineCarrier type;

    @NonNull
    private OccObservableList<@NonNull OcEngineApiEntityInstance> entities = Occ.list();

    @NonNull
    private NaturalNumber usedSpace = Natural.ZERO;

    /** Owner entity or building instance ({@link Object} covers both); excluded from identity. */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Nullable
    private Object owner;

    /**
     * Creates an instance without the type deep copy; prefer the factory in the root package, which
     * fills used space and the owner link from the type.
     */
    public OcEngineCarrierInstance(@NonNull String id, @NonNull OcEngineCarrier type) {
        this.id = id;
        this.type = type;
    }
}
