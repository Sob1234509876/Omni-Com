package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiPortalInstance;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.Data;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

/**
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.gt.OcEngineApiPortalInstance}: the
 * live half of the portal pair. The destination starts unset ({@code null}); the portal system
 * skips portals without one, so content must assign a location before the portal is usable.
 */
@Data
public class OcEnginePortalInstance
        implements OcEngineApiPortalInstance {

    @NonNull
    private final String id;

    @NonNull
    private final OcEnginePortal type;

    @Nullable
    private OcEngineApiLocation destination;

    @NonNull
    private NaturalNumber flow;

    /**
     * Creates an instance without the type deep copy; prefer the factory in the root package, which
     * fills the flow budget from the type.
     */
    public OcEnginePortalInstance(@NonNull String id, @NonNull OcEnginePortal type) {
        this.id = id;
        this.type = type;
        this.flow = OcEngineAmounts.natural(type.getMaxFlow());
    }
}
