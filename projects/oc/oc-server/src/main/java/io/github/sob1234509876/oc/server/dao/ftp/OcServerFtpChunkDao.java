package io.github.sob1234509876.oc.server.dao.ftp;

import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import io.github.sob1234509876.oc.server.api.world.OcApiChunkMeta;
import io.github.sob1234509876.osftp.dao.ftp.FtpTemplate;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;

import java.util.Optional;

/**
 * The chunk tile archive on FTP, wrapping the template into a DAO the way
 * {@code OsaServerFtpAvatarDao} does: {@code save} writes the encoded tile bytes,
 * {@code find} reads them back and {@code exists} probes the file. The path layout is
 * {@code chunkFtpPathPrefix + "/" + dimensionId + "/" + x + "_" + y + ".bin"}; the byte format is
 * documented on {@link io.github.sob1234509876.oc.server.service.OcServerChunkCodec}.
 */
@Slf4j
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerFtpChunkDao implements InitializingBean {

    @NonNull
    private FtpTemplate ftpTemplate;

    @NonNull
    private OcServerPropertyComponent ocServerPropertyComponent;

    @NonNull
    public String pathOf(@NonNull OcApiChunkMeta meta) {
        return ocServerPropertyComponent.getChunkFtpPathPrefix() + "/" + meta.getDimensionId()
                + "/" + meta.getX() + "_" + meta.getY() + ".bin";
    }

    /** Stores the encoded tile bytes for the chunk, creating the dimension directory on demand. */
    public void save(@NonNull OcApiChunkMeta meta, byte @NonNull [] tiles) {
        var directory = ocServerPropertyComponent.getChunkFtpPathPrefix() + "/" + meta.getDimensionId();

        ftpTemplate.makeDirectories(directory);
        ftpTemplate.writeFile(pathOf(meta), tiles);
    }

    /** The stored tile bytes of the chunk, or empty when the chunk was never archived. */
    @NonNull
    public Optional<byte[]> find(@NonNull OcApiChunkMeta meta) {
        if (!exists(meta))
            return Optional.empty();

        return Optional.of(ftpTemplate.readFile(pathOf(meta)));
    }

    public boolean exists(@NonNull OcApiChunkMeta meta) {
        return ftpTemplate.getFile(pathOf(meta)) != null;
    }

    @Override
    public void afterPropertiesSet() {
        ftpTemplate.makeDirectories(ocServerPropertyComponent.getChunkFtpPathPrefix());
    }

}
