package io.github.sob1234509876.osa.server.dao.ftp;

import io.github.sob1234509876.osa.server.component.OsaServerPropertyComponent;
import io.github.sob1234509876.osa.server.service.OsaServerUtilityService;
import io.github.sob1234509876.osftp.dao.ftp.FtpTemplate;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Repository;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

// Unlike OsaServerFtpAvatarDao this stays off the CrudRepository interface: bio and background
// are two independent single-file resources per user id, so the dao carries one method set per
// resource kind instead of a generic entity contract.
@Data
@NoArgsConstructor
@RequiredArgsConstructor
@Repository
public class OsaServerFtpProfileResourceDao implements InitializingBean {

    @NonNull
    private FtpTemplate ftpTemplate;

    @NonNull
    private OsaServerUtilityService osaServerUtilityService;

    @NonNull
    private OsaServerPropertyComponent osaServerPropertyComponent;

    public void saveBio(long id, @NonNull String bio) {
        var path = osaServerUtilityService.getBioFtpPath(String.valueOf(id));

        ftpTemplate.writeFile(path, bio.getBytes(StandardCharsets.UTF_8));
    }

    public @NonNull Optional<@NonNull String> findBio(long id) {
        if (!existsBio(id))
            return Optional.empty();

        var path = osaServerUtilityService.getBioFtpPath(String.valueOf(id));

        return Optional.of(new String(ftpTemplate.readFile(path), StandardCharsets.UTF_8));
    }

    public boolean existsBio(long id) {
        var path = osaServerUtilityService.getBioFtpPath(String.valueOf(id));
        return ftpTemplate.getFile(path) != null;
    }

    public void deleteBio(long id) {
        var path = osaServerUtilityService.getBioFtpPath(String.valueOf(id));

        ftpTemplate.deleteFile(path);
    }

    public void saveBackground(long id, byte @NonNull [] image) {
        var path = osaServerUtilityService.getBackgroundFtpPath(String.valueOf(id));

        ftpTemplate.writeFile(path, image);
    }

    public @NonNull Optional<byte @NonNull []> findBackground(long id) {
        if (!existsBackground(id))
            return Optional.empty();

        var path = osaServerUtilityService.getBackgroundFtpPath(String.valueOf(id));

        return Optional.of(ftpTemplate.readFile(path));
    }

    public boolean existsBackground(long id) {
        var path = osaServerUtilityService.getBackgroundFtpPath(String.valueOf(id));
        return ftpTemplate.getFile(path) != null;
    }

    public void deleteBackground(long id) {
        var path = osaServerUtilityService.getBackgroundFtpPath(String.valueOf(id));

        ftpTemplate.deleteFile(path);
    }

    @Override
    public void afterPropertiesSet() {
        ftpTemplate.makeDirectories(osaServerPropertyComponent.getBioFtpPathPrefix());
        ftpTemplate.makeDirectories(osaServerPropertyComponent.getBackgroundFtpPathPrefix());
    }
}
