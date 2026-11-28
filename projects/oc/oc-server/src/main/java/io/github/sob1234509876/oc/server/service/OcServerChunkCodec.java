package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.engine.api.OcEngineApiTile;
import lombok.experimental.UtilityClass;
import lombok.NonNull;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * The pure byte format of a persisted chunk's tile grid, kept free of any engine or IO dependency so
 * it can be unit tested without FTP. Layout (big endian, {@link DataOutputStream}):
 *
 * <pre>
 * int version          - format tag, currently {@link #FORMAT_VERSION}
 * int width            - tile columns (the engine chunk width)
 * int height           - tile rows (the engine chunk height)
 * width * height ints  - row major tile indices, one per tile
 * </pre>
 *
 * <p>The tile index space is the server's fixed tile table (the six noise generator tiles in their
 * generator field order: water, sand, grass, forest, hill, rock — see
 * {@link OcServerContentService#getTileTable()}). The index is what the engine means by "tile
 * registration order"; the version field leaves room for an extended palette if content ever adds
 * tiles beyond the noise set.
 */
@UtilityClass
public class OcServerChunkCodec {

    public static final int FORMAT_VERSION = 1;

    /** Serializes the tile index grid into the format above. */
    @NonNull
    public byte[] encode(int width, int height, @NonNull int[] tileIndices) {
        if (tileIndices.length != width * height)
            throw new IllegalArgumentException("tile index count " + tileIndices.length
                    + " does not fill a " + width + "x" + height + " chunk");

        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeInt(FORMAT_VERSION);
            out.writeInt(width);
            out.writeInt(height);
            for (int index : tileIndices) {
                out.writeInt(index);
            }
        } catch (@NonNull IOException e) {
            // DataOutputStream over a ByteArrayOutputStream never throws IOException in practice.
            throw new RuntimeException(e);
        }
        return bytes.toByteArray();
    }

    /**
     * Parses the format above back into the tile index grid. Rejects foreign versions, dimension
     * mismatches and truncated payloads with {@link IllegalArgumentException} so corrupt FTP files
     * surface loudly instead of silently generating a wrong world.
     */
    @NonNull
    public int[] decode(int width, int height, @NonNull byte[] bytes) {
        try (var in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            var version = in.readInt();

            if (version != FORMAT_VERSION)
                throw new IllegalArgumentException("unsupported chunk format version " + version);

            var storedWidth = in.readInt();
            var storedHeight = in.readInt();

            if (storedWidth != width || storedHeight != height)
                throw new IllegalArgumentException("stored chunk " + storedWidth + "x" + storedHeight
                        + " does not match the expected " + width + "x" + height);

            var indices = new int[width * height];
            for (int i = 0; i < indices.length; i++) {
                indices[i] = in.readInt();
            }
            return indices;
        } catch (@NonNull IOException e) {
            throw new IllegalArgumentException("corrupt chunk payload: " + e.getMessage(), e);
        }
    }

    /** Maps a chunk tile grid into tile table indices; unknown tile names fail fast. */
    @NonNull
    public int[] indicesOf(@NonNull OcEngineApiTile[] tiles,
            @NonNull List<@NonNull String> tileTable) {
        var indices = new int[tiles.length];
        for (int i = 0; i < tiles.length; i++) {
            var index = tileTable.indexOf(tiles[i].getName());

            if (index < 0)
                throw new IllegalArgumentException("tile '" + tiles[i].getName()
                        + "' is not in the server tile table");

            indices[i] = index;
        }
        return indices;
    }

    /** Maps tile table indices back into tile objects; unknown indices fail fast. */
    @NonNull
    public List<@NonNull OcEngineApiTile> tilesOf(@NonNull int[] indices,
            @NonNull List<? extends @NonNull OcEngineApiTile> tileTable) {
        var tiles = new ArrayList<OcEngineApiTile>(indices.length);
        for (int index : indices) {
            if (index < 0 || index >= tileTable.size())
                throw new IllegalArgumentException("tile index " + index + " is outside the tile table");

            tiles.add(tileTable.get(index));
        }
        return tiles;
    }

}
