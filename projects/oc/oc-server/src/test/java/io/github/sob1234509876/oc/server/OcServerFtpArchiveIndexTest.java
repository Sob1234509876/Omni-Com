package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import io.github.sob1234509876.oc.server.api.world.OcServerApiChunkMeta;
import io.github.sob1234509876.oc.server.dao.ftp.OcServerFtpChunkDao;
import io.github.sob1234509876.oc.server.dao.ftp.OcServerFtpChunkDao.OcServerArchivedChunk;
import io.github.sob1234509876.osftp.dao.ftp.FtpTemplate;
import org.apache.commons.net.ftp.FTPFile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The FTP archive index: one listing of the archive tree at build time answers every
// exists/find from memory, a hit costs only the retrieves themselves, writes file their triple
// into the index, and a rebuilt FTP session (or a failed FTP call) rebuilds the index before
// the next read trusts it — correctness first. The template is an in-memory stub standing in
// for the connection; the DAO under test is the real one.
class OcServerFtpArchiveIndexTest {

    // The in-memory FTP edge: a flat path to bytes map plus directory semantics for listFiles.
    // Tracks listing calls — the whole point of the index is how few of them happen.
    private static final class MemoryFtpTemplate extends FtpTemplate {

        private final Map<String, byte[]> files = new ConcurrentHashMap<>();
        private final AtomicBoolean connected = new AtomicBoolean(true);
        private final AtomicInteger listings = new AtomicInteger();
        private final AtomicBoolean failNextList = new AtomicBoolean(false);

        int listingCount() {
            return listings.get();
        }

        void putExternal(String path, byte[] bytes) {
            files.put(path, bytes);
        }

        void setConnected(boolean value) {
            connected.set(value);
        }

        void failNextListing() {
            failNextList.set(true);
        }

        @Override
        public boolean isConnected() {
            return connected.get();
        }

        @Override
        public void makeDirectories(String path) {
            // Directories are implicit in the flat key space.
        }

        @Override
        public FTPFile[] listFiles(String path) {
            listings.incrementAndGet();

            if (failNextList.compareAndSet(true, false))
                throw new RuntimeException("FTP listing failed");

            var entries = new TreeMap<String, FTPFile>();

            for (var key : files.keySet()) {
                if (!key.startsWith(path + "/"))
                    continue;

                var rest = key.substring(path.length() + 1);
                var name = rest.contains("/") ? rest.substring(0, rest.indexOf('/')) : rest;
                var type = rest.contains("/")
                        ? FTPFile.DIRECTORY_TYPE
                        : FTPFile.FILE_TYPE;
                entries.computeIfAbsent(name, ignored -> {
                    var file = new FTPFile();
                    file.setName(name);
                    file.setType(type);
                    return file;
                });
            }

            return entries.values().toArray(new FTPFile[0]);
        }

        @Override
        public byte[] readFile(String path) {
            var bytes = files.get(path);

            // The real retrieve writes nothing for a missing file, so the buffer reads back empty.
            return bytes == null ? new byte[0] : bytes;
        }

        @Override
        public void writeFile(String path, byte[] data) {
            files.put(path, data);
        }
    }

    private static OcServerApiChunkMeta meta(long dimensionId, long x, long y) {
        var meta = new OcServerApiChunkMeta();
        meta.setDimensionId(dimensionId);
        meta.setX(x);
        meta.setY(y);
        meta.setSeed(42L);
        meta.setGeneration(3L);
        return meta;
    }

    private static OcServerFtpChunkDao dao(MemoryFtpTemplate template) {
        var dao = new OcServerFtpChunkDao(template, new OcServerPropertyComponent());

        // The production bean builds the archive index at init; the lazy path would work but
        // the tests then exercise whichever probe triggers the build first.
        dao.afterPropertiesSet();
        return dao;
    }

    @Test
    @DisplayName("未命中：索引一次建树后，未归档区块的 exists/find 零 FTP 列举")
    void aMissAnswersFromTheIndexWithoutTouchingTheConnection() {
        var template = new MemoryFtpTemplate();
        var dao = dao(template);

        assertTrue(template.listingCount() > 0, "the index was built from one tree listing");
        int afterBuild = template.listingCount();

        assertFalse(dao.exists(meta(0L, 5L, 5L)));
        assertEquals(Optional.empty(), dao.find(meta(0L, 5L, 5L)));
        assertFalse(dao.exists(meta(1L, 0L, 0L)));

        assertEquals(afterBuild, template.listingCount(),
                "index lookups cost no FTP listing");
    }

    @Test
    @DisplayName("命中：写入后 exists/find 命中索引，读回 .bin 与两个 sidecar，且不再列举目录")
    void aWriteFilesTheIndexAndAHitReadsBytesOnly() {
        var template = new MemoryFtpTemplate();
        var dao = dao(template);
        int afterBuild = template.listingCount();

        var meta = meta(2L, 3L, 4L);
        dao.save(meta, new byte[] {1, 2, 3});

        assertTrue(dao.exists(meta), "the write filed the triple into the index");
        Optional<OcServerArchivedChunk> found = dao.find(meta);
        assertTrue(found.isPresent());
        assertArrayEquals(new byte[] {1, 2, 3}, found.get().tiles());
        assertEquals(42L, found.get().seed());
        assertEquals(3L, found.get().generation());
        assertEquals(afterBuild, template.listingCount(),
                "the hit path performs no directory listing at all");

        assertFalse(dao.exists(meta(2L, 9L, 9L)), "a sibling chunk without an archive still misses");
    }

    @Test
    @DisplayName("sidecar 缺失：旧格式归档读为 NO_SEED / NO_GENERATION")
    void aLegacyArchiveWithoutSidecarsReadsAsUnstamped() {
        var template = new MemoryFtpTemplate();
        // The legacy archive is on the tree before the index builds, so the build sees it.
        template.putExternal("oc-chunk/0/7_7.bin", new byte[] {9});
        var dao = dao(template);

        var found = dao.find(meta(0L, 7L, 7L)).orElseThrow();
        assertArrayEquals(new byte[] {9}, found.tiles());
        assertEquals(OcServerArchivedChunk.NO_SEED, found.seed());
        assertEquals(OcServerArchivedChunk.NO_GENERATION, found.generation());
    }

    @Test
    @DisplayName("失效重建：断连被下一次探测观察到即整树重列，重连后再列一次，外部写入的新归档可见")
    void aReconnectedSessionRebuildsTheIndexBeforeTrustingIt() {
        var template = new MemoryFtpTemplate();
        var dao = dao(template);
        var meta = meta(0L, 1L, 1L);
        assertFalse(dao.exists(meta));
        int afterBuild = template.listingCount();

        // Another writer (an older deployment, an operator) archives a chunk the index has
        // never heard of, and the session drops: the next probe observes the outage and
        // rebuilds (already seeing the external archive), the reconnect forces one more
        // rebuild because the recorded build state was the disconnected one.
        template.putExternal("oc-chunk/0/1_1.bin", new byte[] {4, 5});
        template.setConnected(false);
        assertTrue(dao.exists(meta), "the outage rebuild already serves the external archive");
        template.setConnected(true);
        assertTrue(dao.exists(meta), "the reconnect rebuild serves it too");
        assertTrue(template.listingCount() > afterBuild, "both rebuilds re-listed the tree");
    }

    @Test
    @DisplayName("异常失效：列举失败让本次读取抛出、索引作废，下一次读取重列成功")
    void aFailedListingInvalidatesTheIndexAndTheNextReadRebuilds() {
        var template = new MemoryFtpTemplate();
        var dao = dao(template);
        dao.save(meta(0L, 2L, 2L), new byte[] {1});
        assertTrue(dao.exists(meta(0L, 2L, 2L)));

        template.failNextListing();
        template.setConnected(false);
        // The observed outage forces a rebuild attempt, the failing listing kills it and the
        // index stays invalidated; the next probe rebuilds cleanly and answers.
        assertThrows(RuntimeException.class, () -> dao.exists(meta(0L, 2L, 2L)));

        template.setConnected(true);
        assertTrue(dao.exists(meta(0L, 2L, 2L)), "the next read rebuilds and answers");
        assertTrue(dao.find(meta(0L, 2L, 2L)).isPresent());
    }
}
