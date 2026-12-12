package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.server.service.OcServerChunkCodec;
import io.github.sob1234509876.oc.server.service.OcServerTilePaletteService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

// The chunk byte format: the tile grid round-trips, and corrupt payloads (foreign version, wrong
// size, truncation) are rejected loudly.
class OcServerChunkCodecTest {

    @Test
    @DisplayName("索引网格编码后原样解码")
    void roundTripPreservesIndices() {
        var indices = new int[]{0, 1, 2, 3, 4, 5, 5, 4, 3, 2, 1, 0};

        var bytes = OcServerChunkCodec.encode(4, 3, indices);
        var decoded = OcServerChunkCodec.decode(4, 3, bytes);

        assertArrayEquals(indices, decoded);
    }

    @Test
    @DisplayName("tile 表映射：噪声六砖按固定顺序编号")
    void tileTableMapsByName() {
        var palette = new OcServerTilePaletteService();

        assertEquals(6, palette.getTileNames().size());
        assertEquals("water", palette.getTileNames().get(0));
        assertEquals("rock", palette.getTileNames().get(5));

        var indices = OcServerChunkCodec.indicesOf(
                new io.github.sob1234509876.oc.engine.api.OcEngineApiTile[]{
                        palette.getTileTable().get(3), palette.getTileTable().get(1)},
                palette.getTileNames());
        assertArrayEquals(new int[]{3, 1}, indices);

        var tiles = OcServerChunkCodec.tilesOf(indices, palette.getTileTable());
        assertEquals("forest", tiles.get(0).getNameKey());
        assertEquals("sand", tiles.get(1).getNameKey());
    }

    @Test
    @DisplayName("版本不符、尺寸不符、截断的存档全部拒绝")
    void corruptPayloadsRejected() throws IOException {
        var bytes = OcServerChunkCodec.encode(2, 2, new int[]{0, 0, 0, 0});

        // foreign version
        var wrongVersion = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(wrongVersion)) {
            out.writeInt(99);
            out.writeInt(2);
            out.writeInt(2);
            out.writeInt(0);
            out.writeInt(0);
            out.writeInt(0);
            out.writeInt(0);
        }
        assertThrows(IllegalArgumentException.class, () -> OcServerChunkCodec.decode(2, 2, wrongVersion.toByteArray()));

        // dimension mismatch
        assertThrows(IllegalArgumentException.class, () -> OcServerChunkCodec.decode(4, 4, bytes));

        // truncated payload
        assertThrows(IllegalArgumentException.class, () -> OcServerChunkCodec.decode(2, 2, java.util.Arrays.copyOf(bytes, 6)));

        // wrong index count on encode
        assertThrows(IllegalArgumentException.class, () -> OcServerChunkCodec.encode(2, 2, new int[]{0, 0}));
    }

}
