package io.github.sob1234509876.oc.engine.gt;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.api.OcEngineApiLocation;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortalInstance;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.Data;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

// Implementation of OcEngineApiPortalInstance: the live half of the portal pair. The destination
// starts unset (null); the portal system skips portals without one, so content must assign a
// location before the portal is usable.
@Data
public class OcEnginePortalInstance
        implements OcEngineApiPortalInstance {

    @NonNull
    private final String id;

    @NonNull
    private final OcEnginePortal type;

    @Nullable
    private OcEngineApiLocation destination;

    // The tile the portal stands on (the footprint's top-left tile), set when the portal is
    // placed; null while the portal exists only as an unplaced instance.
    @Nullable
    private OcEngineApiLocation location;

    @NonNull
    private OcGggIntegerNumber flow;

    // Creates an instance without the type deep copy; prefer the factory in the root package,
    // which fills the flow budget from the type.
    public OcEnginePortalInstance(@NonNull String id, @NonNull OcEnginePortal type) {
        this.id = id;
        this.type = type;
        this.flow = OcEngineAmounts.natural(type.getMaxFlow());
    }
}
