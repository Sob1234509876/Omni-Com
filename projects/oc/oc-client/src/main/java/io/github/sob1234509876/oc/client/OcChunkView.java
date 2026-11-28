package io.github.sob1234509876.oc.client;

import io.github.sob1234509876.oc.server.api.entity.OcApiBuilding;
import io.github.sob1234509876.oc.server.api.entity.OcApiEntity;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import java.util.List;

/**
 * The client-side shape of oc-server's {@code GET /public/chunk} payload. The server type
 * ({@code OcServerChunkView}) is server-internal, so the client re-declares the JSON contract
 * here: {@code palette} is the server tile table (the six noise tiles in codec index order) and
 * {@code indices} is the row-major tile grid, one palette position per tile (64x64 tiles per
 * chunk; {@code x}/{@code y} are chunk coordinates, not tile coordinates). Entities and
 * buildings are the live instances standing in the chunk (bullets excluded), serialized as
 * their oc-server-api DTOs so they deserialize straight into {@link OcApiEntity} /
 * {@link OcApiBuilding}.
 *
 * <p>A Lombok {@code @Data} class mirroring the server DTO field-for-field -- the wire-DTO
 * habit of the sibling clients -- rather than a record; only {@code indices} deviates into an
 * {@code int[]}, because the JSON number array binds natively and matches the row-major int
 * grid the engine and the FTP chunk codec work with.
 */
@Data
@NoArgsConstructor
public class OcChunkView {

    private long dimensionId;

    private long x;

    private long y;

    private long creationDate;

    @NonNull
    private List<@NonNull String> palette = List.of();

    /** Row-major tile grid, one palette position per tile. */
    private int[] indices = new int[0];

    @NonNull
    private List<@NonNull OcApiEntity> entities = List.of();

    @NonNull
    private List<@NonNull OcApiBuilding> buildings = List.of();

}
