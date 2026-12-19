package io.github.sob1234509876.oc.server.dao.ftp;

import io.github.sob1234509876.oc.server.api.world.OcServerApiChunkMeta;
import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import io.github.sob1234509876.osftp.dao.ftp.FtpTemplate;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.ToString;
import org.apache.commons.net.ftp.FTPFile;
import org.springframework.beans.factory.InitializingBean;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

// The chunk tile archive on FTP, wrapping the template into a DAO the way
// OsaServerFtpAvatarDao does: save writes the encoded tile bytes, find reads them back and exists
// probes the file. The path layout is chunkFtpPathPrefix + "/" + dimensionId + "/" + x + "_" + y
// + ".bin"; the byte format is documented on OcServerChunkCodec.
//
// Each archive carries two sidecars (same layout, ".seed" and ".generation"): the world seed
// and the terrain generation scheme the tiles were generated under, stored next to the bytes
// because the .bin format is the codec's documented contract and stays untouched. The caller
// rejects an archive whose seed differs from the live world (stale terrain of a previous
// world) or whose generation differs from the live scheme (stale terrain of a previous
// scheme) and regenerates; a legacy archive missing a sidecar reads as NO_SEED /
// NO_GENERATION and takes the same path.
//
// Archive index. The template's getFile probes a path by listing the whole parent directory
// (its own header says "extremely inefficient"), and one find used to pay that three times
// (the .bin probe plus the two sidecar probes) — under FTP latency a single chunk restore read
// pinned the calling thread for seconds, which was a whole tick when the restore sweep ran on
// the tick thread. This DAO therefore keeps an in-memory index of the archive tree: one
// listing of the archive root (the dimension directories) plus one listing per dimension
// directory at build time, then every exists/find answers from the index and a hit costs only
// the retrieves themselves. Writes update the index in place; any FTP exception invalidates
// it, and a rebuilt template session (isConnected flips against the state the index was built
// under) rebuilds it wholesale on the next read — correctness first, one extra listing pair
// on the next probe.
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerFtpChunkDao implements InitializingBean {

    @NonNull
    private FtpTemplate ftpTemplate;

    @NonNull
    private OcServerPropertyComponent ocServerPropertyComponent;

    // Dimension directory name to the file names present in it (the x_y.bin / .seed /
    // .generation triples). Concurrent because find serves REST, tick and save threads at once.
    @NonNull
    private final Map<@NonNull String, @NonNull Set<@NonNull String>> archiveIndex = new ConcurrentHashMap<>();

    // Whether archiveIndex reflects a completed listing, and the template's connection state at
    // the moment it did: a mismatch means the session dropped and reconnected underneath the
    // index, and the next read rebuilds it before trusting it.
    private volatile boolean indexReady = false;
    private volatile boolean indexConnectedState = false;

    // Serializes index builds; the ready/connected double check makes concurrent finders share
    // one rebuild instead of stampeding the FTP tree.
    @ToString.Exclude
    @NonNull
    private final Object indexLock = new Object();

    @NonNull
    public String pathOf(@NonNull OcServerApiChunkMeta meta) {
        return ocServerPropertyComponent.getChunkFtpPathPrefix() + "/" + meta.getDimensionId()
                + "/" + meta.getX() + "_" + meta.getY() + ".bin";
    }

    @NonNull
    public String seedPathOf(@NonNull OcServerApiChunkMeta meta) {
        return ocServerPropertyComponent.getChunkFtpPathPrefix() + "/" + meta.getDimensionId()
                + "/" + meta.getX() + "_" + meta.getY() + ".seed";
    }

    @NonNull
    public String generationPathOf(@NonNull OcServerApiChunkMeta meta) {
        return ocServerPropertyComponent.getChunkFtpPathPrefix() + "/" + meta.getDimensionId()
                + "/" + meta.getX() + "_" + meta.getY() + ".generation";
    }

    // The archive index's dimension-directory key and the file-name stem of a meta — derived
    // once per probe instead of string-building the full paths three times.
    @NonNull
    private String dimensionDirOf(@NonNull OcServerApiChunkMeta meta) {
        return String.valueOf(meta.getDimensionId());
    }

    @NonNull
    private String baseNameOf(@NonNull OcServerApiChunkMeta meta) {
        return meta.getX() + "_" + meta.getY();
    }

    // Builds the index the first time a probe needs it (eagerly at bean init) and rebuilds it
    // whenever the FTP session reconnected since the build. Correctness first: an index that
    // may predate a reconnection is never trusted, it is simply listed again.
    private void ensureIndexed() {
        if (indexReady && ftpTemplate.isConnected() == indexConnectedState)
            return;

        synchronized (indexLock) {
            if (indexReady && ftpTemplate.isConnected() == indexConnectedState)
                return;

            rebuildIndex();
            indexConnectedState = ftpTemplate.isConnected();
            indexReady = true;
        }
    }

    // One listing of the archive root (the dimension directories) plus one listing per
    // dimension directory, instead of the per-probe parent listing getFile does.
    private void rebuildIndex() {
        var prefix = ocServerPropertyComponent.getChunkFtpPathPrefix();
        var fresh = new ConcurrentHashMap<@NonNull String, @NonNull Set<@NonNull String>>();

        for (var dimension : ftpTemplate.listFiles(prefix)) {
            if (!dimension.isDirectory())
                continue;

            var files = ConcurrentHashMap.<@NonNull String>newKeySet();

            for (var file : ftpTemplate.listFiles(prefix + "/" + dimension.getName())) {
                if (file.isFile())
                    files.add(file.getName());
            }

            fresh.put(dimension.getName(), files);
        }

        archiveIndex.clear();
        archiveIndex.putAll(fresh);
    }

    // Reflects a completed archive write into the index so the next find needs no listing.
    // Only the per-file sets are touched — when the index has not been built yet the write
    // still lands, and the later build replaces the map wholesale.
    private void indexArchive(@NonNull OcServerApiChunkMeta meta) {
        var files = archiveIndex.computeIfAbsent(dimensionDirOf(meta),
                key -> ConcurrentHashMap.<@NonNull String>newKeySet());
        var stem = baseNameOf(meta);

        files.add(stem + ".bin");
        files.add(stem + ".seed");
        files.add(stem + ".generation");
    }

    // Stores the encoded tile bytes for the chunk with their generation seed and scheme,
    // creating the dimension directory on demand, and files the triple into the archive index.
    // A failed write invalidates the index before propagating, like every other FTP failure.
    public void save(@NonNull OcServerApiChunkMeta meta, byte @NonNull [] tiles) {
        try {
            var directory = ocServerPropertyComponent.getChunkFtpPathPrefix() + "/" + meta.getDimensionId();

            ftpTemplate.makeDirectories(directory);
            ftpTemplate.writeFile(pathOf(meta), tiles);
            ftpTemplate.writeFile(seedPathOf(meta),
                    String.valueOf(meta.getSeed()).getBytes(StandardCharsets.US_ASCII));
            ftpTemplate.writeFile(generationPathOf(meta),
                    String.valueOf(meta.getGeneration()).getBytes(StandardCharsets.US_ASCII));
        } catch (@NonNull RuntimeException e) {
            indexReady = false;
            throw e;
        }

        indexArchive(meta);
    }

    // The stored tile bytes of the chunk plus the seed and generation scheme they were
    // generated under, or empty when the chunk was never archived. The index decides presence
    // (one lookup), a hit retrieves the bytes themselves — the sidecars only when the index
    // says they exist, which is what keeps a legacy archive reading as NO_SEED / NO_GENERATION
    // without probing for them. Any FTP failure invalidates the index before propagating: the
    // connection may have dropped mid-read and the next caller must not trust the old listing.
    @NonNull
    public Optional<OcServerArchivedChunk> find(@NonNull OcServerApiChunkMeta meta) {
        if (!exists(meta))
            return Optional.empty();

        try {
            var files = archiveIndex.get(dimensionDirOf(meta));
            var stem = baseNameOf(meta);
            byte[] tiles = ftpTemplate.readFile(pathOf(meta));

            long seed = OcServerArchivedChunk.NO_SEED;
            if (files != null && files.contains(stem + ".seed")) {
                seed = Long.parseLong(new String(ftpTemplate.readFile(seedPathOf(meta)),
                        StandardCharsets.US_ASCII).trim());
            }

            long generation = OcServerArchivedChunk.NO_GENERATION;
            if (files != null && files.contains(stem + ".generation")) {
                generation = Long.parseLong(new String(ftpTemplate.readFile(generationPathOf(meta)),
                        StandardCharsets.US_ASCII).trim());
            }

            return Optional.of(new OcServerArchivedChunk(tiles, seed, generation));
        } catch (@NonNull RuntimeException e) {
            indexReady = false;
            throw e;
        }
    }

    // Whether the chunk was ever archived: an index lookup, no FTP command at all.
    public boolean exists(@NonNull OcServerApiChunkMeta meta) {
        ensureIndexed();

        var files = archiveIndex.get(dimensionDirOf(meta));

        return files != null && files.contains(baseNameOf(meta) + ".bin");
    }

    @Override
    public void afterPropertiesSet() {
        ftpTemplate.makeDirectories(ocServerPropertyComponent.getChunkFtpPathPrefix());

        // Build the archive index at boot, on one thread, before the first restore can ask for
        // it: the lazy path works (ensureIndexed) but would hand the listing cost to whichever
        // thread touches the archive first.
        ensureIndexed();
    }

    // One archived chunk: the encoded tile bytes plus the world seed and generation scheme they
    // were generated under. NO_SEED / NO_GENERATION mark a legacy archive written before that
    // sidecar contract (the sidecar file is missing).
    public record OcServerArchivedChunk(byte @NonNull [] tiles, long seed, long generation) {

        public static final long NO_SEED = Long.MIN_VALUE;

        public static final long NO_GENERATION = Long.MIN_VALUE;
    }

}
