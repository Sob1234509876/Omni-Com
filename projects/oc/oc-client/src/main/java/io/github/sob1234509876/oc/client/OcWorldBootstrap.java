package io.github.sob1234509876.oc.client;

import io.github.sob1234509876.oc.server.api.world.OcApiDimension;
import io.github.sob1234509876.oc.server.api.world.OcApiWorld;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The client-side shape of oc-server's {@code GET /public/world/bootstrap} composite: the
 * world document plus every dimension as its DTO (the server builds it as a plain
 * {@code world}/{@code dimensions} map, there is no server-side DTO to import).
 *
 * <p>A record because it is inert response data -- the oc-library value-type habit. The
 * sibling clients have no composite-response precedent, so this is the first one;
 * {@link OcChunkView} stays a Lombok {@code @Data} class instead because it mirrors a
 * server-internal DTO field-for-field. Jackson reads records through the canonical
 * constructor with no Lombok involvement.
 */
public record OcWorldBootstrap(@Nullable OcApiWorld world, @NonNull List<@NonNull OcApiDimension> dimensions) {

    public OcWorldBootstrap {
        // The server assembles the map by hand; a missing dimensions key must not NPE the caller.
        if (dimensions == null)
            dimensions = List.of();
    }

}
