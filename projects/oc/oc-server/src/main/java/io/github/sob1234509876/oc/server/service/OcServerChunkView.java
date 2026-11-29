package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiSingleColorRenderInstruction;
import io.github.sob1234509876.oc.server.api.entity.OcApiBuilding;
import io.github.sob1234509876.oc.server.api.entity.OcApiEntity;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import java.util.List;

/**
 * The {@code GET /public/chunk} payload. {@code palette} is the server tile table (the six noise
 * tile names in codec index order); {@code indices} is the row major tile grid, one palette position
 * per tile — the same JSON form the FTP binary format encodes, so the client and the archive agree.
 * {@code renders} is the render pipeline's input: one single color instruction per palette entry,
 * one to one with {@code palette} — each describes a tile type's look ({@code type}+{@code color},
 * no coordinates) and the client instantiates it per cell from the indices; {@code palette}+
 * {@code indices} stay untouched for the FTP codec and older clients. Entities and buildings are
 * the live instances standing in the chunk (bullets excluded).
 */
@Data
@NoArgsConstructor
public class OcServerChunkView {

    private long dimensionId;

    private long x;

    private long y;

    private long creationDate;

    @NonNull
    private List<@NonNull String> palette = List.of();

    @NonNull
    private List<@NonNull Integer> indices = List.of();

    /**
     * One single color render instruction per palette entry, one to one with {@link #palette}
     * (index {@code i} describes the type {@code palette[i]} names): the instruction is type level
     * — {@code type}+{@code color}, no coordinates — and the client places it per cell from
     * {@link #indices}.
     */
    @NonNull
    private List<@NonNull OcEngineApiSingleColorRenderInstruction> renders = List.of();

    @NonNull
    private List<@NonNull OcApiEntity> entities = List.of();

    @NonNull
    private List<@NonNull OcApiBuilding> buildings = List.of();

}
