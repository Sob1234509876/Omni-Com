package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.engine.api.render.OcEngineApiSingleColorRenderInstruction;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiBuilding;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntity;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiPortal;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import java.util.List;

// The GET /public/oc/chunk payload. palette is the server tile table (the six noise tile names in
// codec index order); indices is the row major tile grid, one palette position per tile — the same
// JSON form the FTP binary format encodes, so the client and the archive agree. renders is the
// render pipeline's input: one single color instruction per palette entry, one to one with
// palette — each describes a tile type's look (type+color, no coordinates) and the client
// instantiates it per cell from the indices; palette+indices stay untouched for the FTP codec and
// older clients. paletteTags is the per-palette-entry tile-tag projection (index aligned with
// palette) the client's build preview checks candidate ground against. Entities and buildings are
// the live instances standing in the chunk (bullets excluded); portals are the placed gates whose
// anchor tile falls into the chunk (portals live on the dimension, not in a chunk, so the anchor
// bounds decide).
@Data
@NoArgsConstructor
public class OcServerChunkView {

    private long dimensionId;

    private long x;

    private long y;

    private long creationDate;

    @NonNull
    private List<@NonNull String> palette = List.of();

    // One tile-tag name-key list per palette entry, one to one with palette: paletteTags[i] names
    // the tags the tile type palette[i] carries (empty when it carries none). The client's build
    // preview checks a candidate cell's tile tags against the building's tilesCanBeOn from this
    // map, so the ground check matches the server's build gate.
    @NonNull
    private List<@NonNull List<@NonNull String>> paletteTags = List.of();

    @NonNull
    private List<@NonNull Integer> indices = List.of();

    // One single color render instruction per palette entry, one to one with palette (index i
    // describes the type palette[i] names): the instruction is type level — type+color, no
    // coordinates — and the client places it per cell from indices.
    @NonNull
    private List<@NonNull OcEngineApiSingleColorRenderInstruction> renders = List.of();

    @NonNull
    private List<@NonNull OcServerApiEntity> entities = List.of();

    @NonNull
    private List<@NonNull OcServerApiBuilding> buildings = List.of();

    @NonNull
    private List<@NonNull OcServerApiPortal> portals = List.of();

}
