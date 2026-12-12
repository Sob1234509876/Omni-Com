package io.github.sob1234509876.oc.server.dao.ftp;

import io.github.sob1234509876.oc.server.api.world.OcServerApiChunkMeta;
import io.github.sob1234509876.oc.server.component.OcServerPropertyComponent;
import io.github.sob1234509876.osftp.dao.ftp.FtpTemplate;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.InitializingBean;

import java.util.Optional;

// The chunk tile archive on FTP, wrapping the template into a DAO the way
// OsaServerFtpAvatarDao does: save writes the encoded tile bytes, find reads them back and exists
// probes the file. The path layout is chunkFtpPathPrefix + "/" + dimensionId + "/" + x + "_" + y
// + ".bin"; the byte format is documented on OcServerChunkCodec.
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

    // Stores the encoded tile bytes for the chunk, creating the dimension directory on demand.
    public void save(@NonNull OcServerApiChunkMeta meta, byte @NonNull [] tiles) {
        var directory = ocServerPropertyComponent.getChunkFtpPathPrefix() + "/" + meta.getDimensionId();

        ftpTemplate.makeDirectories(directory);
        ftpTemplate.writeFile(pathOf(meta), tiles);
    }

    // The stored tile bytes of the chunk, or empty when the chunk was never archived.
    @NonNull
    public Optional<byte[]> find(@NonNull OcServerApiChunkMeta meta) {
        if (!exists(meta))
            return Optional.empty();

        return Optional.of(ftpTemplate.readFile(pathOf(meta)));
    }

    public boolean exists(@NonNull OcServerApiChunkMeta meta) {
        return ftpTemplate.getFile(pathOf(meta)) != null;
    }

    @Override
    public void afterPropertiesSet() {
        ftpTemplate.makeDirectories(ocServerPropertyComponent.getChunkFtpPathPrefix());
    }

}
