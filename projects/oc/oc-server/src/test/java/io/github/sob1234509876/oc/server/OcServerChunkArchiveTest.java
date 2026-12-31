package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.gt.OcEngineTileTag;
import io.github.sob1234509876.oc.server.api.world.OcServerApiChunkMeta;
import io.github.sob1234509876.oc.server.dao.ftp.OcServerFtpChunkDao;
import io.github.sob1234509876.oc.server.service.OcServerChunkCodec;
import io.github.sob1234509876.oc.server.service.OcServerChunkView;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The chunk archive staleness contract at the unloadedChunkView layer: an archive serves only
// when its world seed AND its generation scheme match the live engine, everything else (old
// world, old scheme) regenerates and is overwritten with the current meta. The FTP edge is an
// in-memory stub of the real DAO, so the sidecar contract is exercised through save/find
// exactly like the production path.
class OcServerChunkArchiveTest {

    // The in-memory FTP edge: a map from the chunk meta key to the archived record. save
    // records the meta's seed and generation exactly like the real sidecar writer, so the
    // tests assert the full seed + generation contract.
    private static OcServerFtpChunkDao memoryChunkDao() {
        var files = new LinkedHashMap<String, OcServerFtpChunkDao.OcServerArchivedChunk>();
        return new OcServerFtpChunkDao() {
            @Override
            public void save(OcServerApiChunkMeta meta, byte[] tiles) {
                files.put(keyOf(meta), new OcServerFtpChunkDao.OcServerArchivedChunk(
                        tiles, meta.getSeed(), meta.getGeneration()));
            }

            @Override
            public Optional<OcServerFtpChunkDao.OcServerArchivedChunk> find(
                    OcServerApiChunkMeta meta) {
                return Optional.ofNullable(files.get(keyOf(meta)));
            }

            @Override
            public boolean exists(OcServerApiChunkMeta meta) {
                return files.containsKey(keyOf(meta));
            }
        };
    }

    private static String keyOf(OcServerApiChunkMeta meta) {
        return meta.getDimensionId() + "/" + meta.getX() + "_" + meta.getY();
    }

    // One archive pre-seeded for chunk (1, 0) of the surface dimension under a meta the test
    // controls (seed and generation chosen by the caller), filled with one single tile index
    // so a served archive is unmistakable in the view.
    private static OcServerApiChunkMeta seedArchive(OcServerTestSupport.Fixture fx,
            OcServerFtpChunkDao dao, long savedSeed, long savedGeneration, int tileIndex) {
        var meta = new OcServerApiChunkMeta();
        meta.setDimensionId(0L);
        meta.setX(1L);
        meta.setY(0L);
        meta.setSeed(savedSeed);
        meta.setGeneration(savedGeneration);
        int[] indices = new int[OcEngineChunk.DEFAULT_WIDTH * OcEngineChunk.DEFAULT_HEIGHT];
        Arrays.fill(indices, tileIndex);
        dao.save(meta, OcServerChunkCodec.encode(OcEngineChunk.DEFAULT_WIDTH,
                OcEngineChunk.DEFAULT_HEIGHT, indices));
        return meta;
    }

    private static boolean allTilesAre(OcServerChunkView view, int tileIndex) {
        return view.getIndices().stream().allMatch(index -> index == tileIndex);
    }

    @Test
    @DisplayName("存档代数：旧 generation 的存档按陈旧处理，重新生成并以新元数据覆盖存档")
    void staleGenerationArchiveIsRegeneratedAndOverwritten() {
        var dao = memoryChunkDao();
        var fx = OcServerTestSupport.archiveFixture(dao);
        // Index 0 is water: an all-water chunk never comes out of the noise generator's full
        // grid, so serving it would mean the stale archive won.
        var savedMeta = seedArchive(fx, dao, fx.engine.getSeed(), 1L, 0);

        OcServerChunkView view = fx.engineService.chunkView(0L, 1L, 0L);

        assertFalse(allTilesAre(view, 0), "the stale generation-1 archive must not be served");
        // The archive was overwritten with the current seed and generation stamp.
        var overwritten = dao.find(savedMeta).orElseThrow();
        assertEquals(fx.engine.getSeed(), overwritten.seed());
        assertEquals(OcServerEngineService.CHUNK_GENERATION_VERSION, overwritten.generation());
        // The staged apply task replays the regenerated tiles into the live chunk on the next
        // tick, so the served view and the engine world agree — tile for tile with a fresh
        // generation.
        fx.engine.tick();
        var dimension = fx.engine.dimensions().get(0);
        var expected = dimension.getGenerator().generate(dimension, 1L, 0L);
        var chunk = dimension.loadChunk(1L, 0L);
        for (int y = 0; y < OcEngineChunk.DEFAULT_HEIGHT; y++) {
            for (int x = 0; x < OcEngineChunk.DEFAULT_WIDTH; x++) {
                assertEquals(expected.getTileInstance(x, y).getType(),
                        chunk.getTileInstance(x, y).getType(),
                        "the live chunk must carry the regenerated terrain");
            }
        }
    }

    @Test
    @DisplayName("存档命中：seed 与 generation 均匹配的存档被原样服务")
    void matchingArchiveIsServed() {
        var dao = memoryChunkDao();
        var fx = OcServerTestSupport.archiveFixture(dao);
        seedArchive(fx, dao, fx.engine.getSeed(),
                OcServerEngineService.CHUNK_GENERATION_VERSION, 2);

        OcServerChunkView view = fx.engineService.chunkView(0L, 1L, 0L);

        assertTrue(allTilesAre(view, 2),
                "a matching archive must be served instead of regenerated");
    }

    @Test
    @DisplayName("种子校验保持：旧种子的存档仍按陈旧处理并重新生成")
    void staleSeedArchiveIsRegenerated() {
        var dao = memoryChunkDao();
        var fx = OcServerTestSupport.archiveFixture(dao);
        seedArchive(fx, dao, fx.engine.getSeed() + 1L,
                OcServerEngineService.CHUNK_GENERATION_VERSION, 0);

        OcServerChunkView view = fx.engineService.chunkView(0L, 1L, 0L);

        assertFalse(allTilesAre(view, 0), "the stale seed archive must not be served");
    }

    @Test
    @DisplayName("命中存档恢复的瓦片与活生成器瓦片同源：绑定的调色板让恢复地面携带 enrichment 标签")
    void servedArchiveTilesCarryTheEnrichedTags() {
        var dao = memoryChunkDao();
        var fx = OcServerTestSupport.archiveFixture(dao);
        // Stamp the enrichment a production content plugin applies to the generator's own
        // tiles (buildable on grass), then bind the palette onto those tiles — the same
        // two steps the engine service runs, in the same order, against real content.
        var buildable = new OcEngineTileTag("oc.servertest.tile-tag.buildable",
                "oc.servertest.tile-tag.buildable.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
        var grass = fx.engine.dimensions().get(0).getGenerator().getGrass();
        grass.getTags().add(buildable);
        fx.tilePalette.bindLiveTiles(
                fx.engine.dimensions().get(0).getGenerator().getSpawnPalette());

        // Index 2 is grass: the tile the stamp enriched.
        seedArchive(fx, dao, fx.engine.getSeed(),
                OcServerEngineService.CHUNK_GENERATION_VERSION, 2);

        fx.engineService.chunkView(0L, 1L, 0L);
        fx.engine.tick();
        var chunk = fx.engine.dimensions().get(0).loadChunk(1L, 0L);
        var tileType = chunk.getTileInstance(0, 0).getType();

        assertTrue(tileType.getTags().stream()
                        .anyMatch(tag -> tag.getNameKey().endsWith("buildable")),
                "restored tiles must share identity with the live enriched generator tiles "
                        + "(bound palette) or every build order on restored ground drops");
    }

    @Test
    @DisplayName("未加载 chunk 视图：paletteTags 与 palette 一一对应，grass 带生成器上的 buildable 标签")
    void unloadedChunkViewCarriesPaletteTagsFromTheLiveGenerator() {
        var dao = memoryChunkDao();
        var fx = OcServerTestSupport.archiveFixture(dao);
        // Stamp the tag onto the live generator's grass tile, the same instance the spawn palette
        // and the generator's chunks share.
        var buildable = new OcEngineTileTag("oc.servertest.tile-tag.buildable",
                "oc.servertest.tile-tag.buildable.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
        var dimension = fx.engine.dimensions().get(0);
        dimension.getGenerator().getGrass().getTags().add(buildable);

        // (1, 0) is unloaded: the view answers from the noise preview path.
        OcServerChunkView view = fx.engineService.chunkView(0L, 1L, 0L);

        var palette = view.getPalette();
        var paletteTags = view.getPaletteTags();
        var spawnPalette = dimension.getGenerator().getSpawnPalette();
        assertEquals(palette.size(), paletteTags.size(), "one tag list per palette entry");
        for (int i = 0; i < palette.size(); i++) {
            assertEquals(spawnPalette.get(i).getNameKey(), palette.get(i),
                    "palette[" + i + "] is the spawn palette entry of the same name");
            assertEquals(spawnPalette.get(i).getTags().stream()
                            .map(tag -> tag.getNameKey()).toList(),
                    paletteTags.get(i),
                    "paletteTags[" + i + "] is the live tile's tag list");
        }
        int grass = palette.indexOf("grass");
        assertTrue(grass >= 0, "the palette names the grass tile");
        assertTrue(paletteTags.get(grass).contains(buildable.getNameKey()),
                "grass carries the buildable tag stamped on the live generator tile");
    }

}
