package io.github.sob1234509876.oc.server.dao.ftp;

import io.github.sob1234509876.oc.server.api.world.OcServerApiChunkMeta;
import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import io.github.sob1234509876.osftp.dao.ftp.FtpTemplate;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.InitializingBean;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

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
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerFtpChunkDao implements InitializingBean {

    @NonNull
    private FtpTemplate ftpTemplate;

    @NonNull
    private OcServerPropertyComponent ocServerPropertyComponent;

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

    // Stores the encoded tile bytes for the chunk with their generation seed and scheme,
    // creating the dimension directory on demand.
    public void save(@NonNull OcServerApiChunkMeta meta, byte @NonNull [] tiles) {
        var directory = ocServerPropertyComponent.getChunkFtpPathPrefix() + "/" + meta.getDimensionId();

        ftpTemplate.makeDirectories(directory);
        ftpTemplate.writeFile(pathOf(meta), tiles);
        ftpTemplate.writeFile(seedPathOf(meta),
                String.valueOf(meta.getSeed()).getBytes(StandardCharsets.US_ASCII));
        ftpTemplate.writeFile(generationPathOf(meta),
                String.valueOf(meta.getGeneration()).getBytes(StandardCharsets.US_ASCII));
    }

    // The stored tile bytes of the chunk plus the seed and generation scheme they were
    // generated under, or empty when the chunk was never archived.
    @NonNull
    public Optional<OcServerArchivedChunk> find(@NonNull OcServerApiChunkMeta meta) {
        if (!exists(meta))
            return Optional.empty();

        long seed = OcServerArchivedChunk.NO_SEED;
        if (ftpTemplate.getFile(seedPathOf(meta)) != null) {
            seed = Long.parseLong(new String(ftpTemplate.readFile(seedPathOf(meta)),
                    StandardCharsets.US_ASCII).trim());
        }
        long generation = OcServerArchivedChunk.NO_GENERATION;
        if (ftpTemplate.getFile(generationPathOf(meta)) != null) {
            generation = Long.parseLong(new String(ftpTemplate.readFile(generationPathOf(meta)),
                    StandardCharsets.US_ASCII).trim());
        }
        return Optional.of(new OcServerArchivedChunk(ftpTemplate.readFile(pathOf(meta)), seed,
                generation));
    }

    public boolean exists(@NonNull OcServerApiChunkMeta meta) {
        return ftpTemplate.getFile(pathOf(meta)) != null;
    }

    @Override
    public void afterPropertiesSet() {
        ftpTemplate.makeDirectories(ocServerPropertyComponent.getChunkFtpPathPrefix());
    }

    // One archived chunk: the encoded tile bytes plus the world seed and generation scheme they
    // were generated under. NO_SEED / NO_GENERATION mark a legacy archive written before that
    // sidecar contract (the sidecar file is missing).
    public record OcServerArchivedChunk(byte @NonNull [] tiles, long seed, long generation) {

        public static final long NO_SEED = Long.MIN_VALUE;

        public static final long NO_GENERATION = Long.MIN_VALUE;
    }

}
