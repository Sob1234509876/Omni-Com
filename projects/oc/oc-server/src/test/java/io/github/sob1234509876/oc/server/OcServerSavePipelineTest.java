package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTile;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntity;
import io.github.sob1234509876.oc.server.api.world.OcServerApiChunkMeta;
import io.github.sob1234509876.oc.server.dao.ftp.OcServerFtpChunkDao;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The save pipeline: the save thread reads the dirty map as an immutable snapshot every cycle
// (entries stay filed, so nothing a tick filed can ever be dropped), the FTP pass writes only
// chunks whose tile indices no longer match the last archive, and a failed restore IO backs off
// exponentially instead of retrying at full price every tick.
class OcServerSavePipelineTest {

    private static final long CHUNK_X = 1L;
    private static final long CHUNK_Y = 0L;

    // The in-memory FTP edge with call counters: the save-count diff proves the dirty-chunk-only
    // write behaviour, the find counter proves the restore backoff. Concurrent containers — the
    // stress test drives save and tick from two threads at once.
    private static class CountingChunkDao extends OcServerFtpChunkDao {

        private final Map<String, OcServerFtpChunkDao.OcServerArchivedChunk> files = new java.util.concurrent.ConcurrentHashMap<>();
        private final AtomicInteger saves = new AtomicInteger();
        private final Map<String, AtomicInteger> finds = new java.util.concurrent.ConcurrentHashMap<>();
        private final String throwOnFind;

        CountingChunkDao(String throwOnFind) {
            this.throwOnFind = throwOnFind;
        }

        int saveCount() {
            return saves.get();
        }

        int findCount(String key) {
            var counter = finds.get(key);
            return counter == null ? 0 : counter.get();
        }

        private String keyOf(OcServerApiChunkMeta meta) {
            return meta.getDimensionId() + "/" + meta.getX() + "_" + meta.getY();
        }

        @Override
        public void save(OcServerApiChunkMeta meta, byte[] tiles) {
            saves.incrementAndGet();
            files.put(keyOf(meta), new OcServerFtpChunkDao.OcServerArchivedChunk(
                    tiles, meta.getSeed(), meta.getGeneration()));
        }

        @Override
        public Optional<OcServerFtpChunkDao.OcServerArchivedChunk> find(OcServerApiChunkMeta meta) {
            var key = keyOf(meta);
            finds.computeIfAbsent(key, k -> new AtomicInteger()).incrementAndGet();

            if (key.equals(throwOnFind))
                throw new RuntimeException("FTP edge down for " + key);

            return Optional.ofNullable(files.get(key));
        }

        @Override
        public boolean exists(OcServerApiChunkMeta meta) {
            return files.containsKey(keyOf(meta));
        }
    }

    private static OcServerTestSupport.Fixture fixture(CountingChunkDao chunkDao) {
        return new OcServerTestSupport.Fixture(42L, true, chunkDao);
    }

    @Test
    @DisplayName("快照幂等重存：脏表不清空，连续 saveOnce 重存同一条目且无副作用")
    void saveOnceConsumesTheDirtySnapshotIdempotently() {
        var fx = fixture(new CountingChunkDao(""));
        var dimension = fx.engine.dimensions().get(0);
        var type = (io.github.sob1234509876.oc.engine.gt.OcEngineEntity) fx.engine
                .registryOf(io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity.class)
                .get(OcServerTestContent.HAULER_ENTITY_KEY);
        var hauler = io.github.sob1234509876.oc.engine.OcEngineInstances.spawn(fx.engine, type,
                dimension, 70L, 9L);
        long docId = OcServerEngineService.apiId(hauler.getId());

        fx.engineService.tickOnce();

        // The dirty map is never drained: the entry the tick filed stays, and every save pass
        // re-saves it from the snapshot until the id leaves the world.
        var filedKeys = java.util.Set.copyOf(fx.dirtyTracker.getDirty().keySet());
        assertTrue(filedKeys.contains("entity:" + docId), "the entry stays filed after the tick");

        fx.engineService.saveOnce();
        fx.engineService.saveOnce();

        assertTrue(filedKeys.contains("entity:" + docId), "the second pass did not clear the map");
        assertEquals(filedKeys, fx.dirtyTracker.getDirty().keySet(),
                "idempotent re-saves leave the dirty map untouched");
        assertTrue(fx.entityDao.entities.containsKey(docId), "the payload reached Mongo");
        assertEquals(1, fx.entityDao.entities.size(), "no duplicate documents");
        assertTrue(fx.dirtyTracker.getRemovals().isEmpty(), "no removal keys were invented");
    }

    @Test
    @DisplayName("静态实体不丢：最后一次变更进入脏表后，后续每个保存周期都携带它落盘")
    void aStaticEntityKeepsBeingSavedOnEveryLaterPass() {
        var fx = fixture(new CountingChunkDao(""));
        var dimension = fx.engine.dimensions().get(0);
        var type = (io.github.sob1234509876.oc.engine.gt.OcEngineEntity) fx.engine
                .registryOf(io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity.class)
                .get(OcServerTestContent.HAULER_ENTITY_KEY);
        var hauler = io.github.sob1234509876.oc.engine.OcEngineInstances.spawn(fx.engine, type,
                dimension, 70L, 9L);
        long docId = OcServerEngineService.apiId(hauler.getId());

        fx.engineService.tickOnce();

        // The unit never moves again — its last state lives only in the dirty map — and yet
        // this and every later save cycle carries the entry until Mongo holds it (the old
        // drop-oldest queue lost exactly this document forever).
        fx.engineService.saveOnce();
        assertTrue(fx.entityDao.entities.containsKey(docId), "the next cycle wrote the document");

        var saved = fx.entityDao.entities.get(docId);
        fx.engineService.saveOnce();
        assertEquals(saved, fx.entityDao.entities.get(docId),
                "later cycles re-save the same last state, nothing lost");
        assertEquals(1, fx.entityDao.entities.size());
    }

    @Test
    @DisplayName("强制落盘不丢：恢复重铸的文档在保存线程延迟任意多个周期后仍然落盘")
    void aForcedSaveSurvivesAnyNumberOfDelayedPasses() {
        var dao = new CountingChunkDao("");
        var fx = fixture(dao);
        var dimension = fx.engine.dimensions().get(0);
        var type = (io.github.sob1234509876.oc.engine.gt.OcEngineEntity) fx.engine
                .registryOf(io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity.class)
                .get(OcServerTestContent.HAULER_ENTITY_KEY);
        var hauler = io.github.sob1234509876.oc.engine.OcEngineInstances.spawn(fx.engine, type,
                dimension, 70L, 9L);
        long oldDocId = OcServerEngineService.apiId(hauler.getId());

        fx.dirtyTracker.afterTick(fx.engine);
        fx.engineService.saveOnce();

        // Evict and reload through the REST chunk view; the staged task re-mints the body and
        // files the forced save. The save thread then "lags" for several whole cycles before
        // its first pass — the forced entry must still be there when it finally runs.
        var chunk = dimension.loadChunk(CHUNK_X, CHUNK_Y);
        chunk.getEntities().remove(hauler);
        dimension.unloadChunk(CHUNK_X, CHUNK_Y);

        fx.engineService.chunkView(0L, CHUNK_X, CHUNK_Y);
        fx.engineService.tickOnce();
        fx.engineService.tickOnce();
        fx.engineService.tickOnce();

        fx.engineService.saveOnce();
        fx.engineService.saveOnce();

        var haulerDocs = fx.entityDao.entities.values().stream()
                .filter(doc -> doc.getTypeName().equals(OcServerTestContent.HAULER_ENTITY_KEY))
                .toList();
        assertEquals(1, haulerDocs.size(), "exactly one document for the unit");
        assertNotEquals(oldDocId, haulerDocs.get(0).getId(), "the survivor is the re-minted document");
        assertFalse(fx.entityDao.entities.containsKey(oldDocId),
                "the consumed document was deleted by a replacement that actually exists");
    }

    @Test
    @DisplayName("FTP 只写脏区块：无变更的保存轮零 FTP 命令，tile 变更后恰好补写该区块")
    void savePassWritesOnlyChunksWhoseTilesChanged() {
        var dao = new CountingChunkDao("");
        var fx = fixture(dao);
        var dimension = fx.engine.dimensions().get(0);
        dimension.loadChunk(0L, 0L);
        // The save pass walks the tick thread's chunk snapshot, published at the afterTick scan
        // (in production every tick does this; the fixture does it by hand here).
        fx.dirtyTracker.afterTick(fx.engine);

        fx.engineService.saveOnce();
        int archived = dao.saveCount();
        assertTrue(archived > 0, "the first pass archives the loaded chunks");

        fx.engineService.saveOnce();
        assertEquals(archived, dao.saveCount(), "a no-change world costs zero FTP commands");

        // Change one tile of the loaded chunk to a type the chunk did not carry before.
        var chunk = dimension.loadChunk(0L, 0L);
        var current = chunk.getTileInstance(1, 1).getType();
        var replacement = differentTileType(dimension, current);
        assertNotNull(replacement, "the fixture world carries a second tile type");
        chunk.setTile(1, 1, replacement);

        fx.engineService.saveOnce();
        assertEquals(archived + 1, dao.saveCount(), "exactly the changed chunk is re-archived");
    }

    // A tile type of the world that differs from the given one, read off a throwaway generated
    // chunk (generation is pure, no engine state touched).
    private OcEngineApiTile differentTileType(OcEngineDimension dimension, OcEngineApiTile current) {
        var generated = dimension.getGenerator().generate(dimension, 7L, 7L);

        for (int tileY = 0; tileY < OcEngineApiChunk.DEFAULT_HEIGHT; tileY++) {
            for (int tileX = 0; tileX < OcEngineApiChunk.DEFAULT_WIDTH; tileX++) {
                var candidate = generated.getTileInstance(tileX, tileY).getType();

                if (candidate != current)
                    return candidate;
            }
        }

        return null;
    }

    @Test
    @DisplayName("恢复退避：IO 失败按 10 tick 起步指数退避，不每 tick 全价重试；到期后再试")
    void aFailedRestoreBacksOffInsteadOfRetryingEveryTick() {
        var dao = new CountingChunkDao("0/" + CHUNK_X + "_" + CHUNK_Y);
        var fx = fixture(dao);
        var dimension = fx.engine.dimensions().get(0);
        var type = (io.github.sob1234509876.oc.engine.gt.OcEngineEntity) fx.engine
                .registryOf(io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity.class)
                .get(OcServerTestContent.HAULER_ENTITY_KEY);
        var hauler = io.github.sob1234509876.oc.engine.OcEngineInstances.spawn(fx.engine, type,
                dimension, 70L, 9L);

        fx.dirtyTracker.afterTick(fx.engine);
        fx.engineService.saveOnce();

        // Pre-restore the origin chunk so the hauler's chunk is the sweep's only candidate.
        fx.engineService.chunkView(0L, 0L, 0L);
        fx.engine.tick();

        // The engine-loaded-chunk scenario: the body vanishes, the chunk stays loaded.
        dimension.loadChunk(CHUNK_X, CHUNK_Y).getEntities().remove(hauler);

        fx.engineService.tickOnce();
        assertEquals(1, dao.findCount("0/" + CHUNK_X + "_" + CHUNK_Y),
                "the failed restore consumed the per-tick IO budget");

        fx.engineService.tickOnce();
        assertEquals(1, dao.findCount("0/" + CHUNK_X + "_" + CHUNK_Y),
                "inside the backoff window no FTP command is spent");

        for (int i = 0; i < OcServerEngineService.RESTORE_BACKOFF_START_TICKS; i++) {
            fx.engine.tick();
        }

        fx.engineService.tickOnce();
        assertEquals(2, dao.findCount("0/" + CHUNK_X + "_" + CHUNK_Y),
                "the backoff expired and the retry ran");
    }

    @Test
    @DisplayName("并发压测：tick 线程持续装卸区块并标脏，保存线程连续消费，全程无 ConcurrentModificationException")
    void theSaveThreadSurvivesConcurrentTickMutations() throws Exception {
        // The archive writes carry a little latency, the way a real FTP edge does — the
        // production CME happened exactly because the tile walk spanned seconds of FTP IO
        // while the tick side churned the chunk collection. Without it the in-memory walk is
        // too fast to ever overlap a mutation.
        var dao = new CountingChunkDao("") {
            @Override
            public void save(OcServerApiChunkMeta meta, byte[] tiles) {
                try {
                    Thread.sleep(1L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                super.save(meta, tiles);
            }
        };
        var fx = fixture(dao);
        var dimension = fx.engine.dimensions().get(0);
        var someTile = dimension.getGenerator().generate(dimension, 9L, 9L)
                .getTileInstance(0, 0).getType();

        var stop = new java.util.concurrent.CountDownLatch(1);
        var tickFailure = new java.util.concurrent.atomic.AtomicReference<Throwable>();
        var saveFailure = new java.util.concurrent.atomic.AtomicReference<Throwable>();

        // Plays the tick thread: loads and evicts chunks (structurally mutating the live chunk
        // collection the way the engine's chunk loading system does), re-tiles the loaded ones
        // and runs full tickOnce passes — which re-publish the save snapshot every time.
        Thread ticker = new Thread(() -> {
            try {
                for (int i = 0; i < 240; i++) {
                    long chunkX = i % 8L;
                    var chunk = dimension.loadChunk(chunkX, 0L);
                    chunk.setTile(i % io.github.sob1234509876.oc.engine.api.OcEngineApiChunk.DEFAULT_WIDTH,
                            0, someTile);

                    if (chunkX == 7L)
                        dimension.unloadChunk(chunkX, 0L);

                    fx.engineService.tickOnce();
                }
            } catch (Throwable t) {
                tickFailure.set(t);
            } finally {
                stop.countDown();
            }
        }, "stress-tick");

        // Plays the save thread: continuous persistence passes against the snapshot while the
        // tick side churns the world. Every pass must run to completion — the pass is
        // Throwable-hardened, so a mid-walk interruption (the CME class of failure) would only
        // show up as a missing completion increment, which is exactly what is asserted.
        Thread saver = new Thread(() -> {
            try {
                while (stop.getCount() > 0) {
                    long before = fx.engineService.getCompletedTileSavePasses().get();
                    fx.engineService.saveOnce();
                    assertEquals(before + 1, fx.engineService.getCompletedTileSavePasses().get(),
                            "a save pass was interrupted mid-walk (a ConcurrentModificationException "
                                    + "class of failure swallows into the log, not the caller)");
                    Thread.sleep(1L);
                }
            } catch (Throwable t) {
                saveFailure.set(t);
            }
        }, "stress-save");

        saver.start();
        ticker.start();
        ticker.join(60_000L);
        saver.join(5_000L);

        assertNull(tickFailure.get(), "the tick side threw: " + tickFailure.get());
        assertNull(saveFailure.get(), "the save side threw: " + saveFailure.get());

        // One quiescent pass to prove both sides end consistent.
        fx.engineService.saveOnce();
        assertTrue(dao.saveCount() > 0, "the churned world was archived");
    }

}
