package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.server.api.player.OcApiPlayer;
import io.github.sob1234509876.oc.server.api.player.OcApiPlayerDao;
import io.github.sob1234509876.osa.api.OsaApiUser;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

// The authenticated principal only carries the OSA user id; the player's full OC extension record
// (OcApiPlayer) is resolved here on demand and lazily created on first sight, so controllers hand
// the business services a complete player again.
@Data
@NoArgsConstructor
@RequiredArgsConstructor
@Service
public class OcServerPlayerService {

    @NonNull
    private OcApiPlayerDao playerDao;

    public @NonNull OcApiPlayer currentPlayer(@NonNull OsaApiUser me) {
        var id = Long.parseLong(me.getUsername());
        var res = playerDao.findById(id);

        if (res.isEmpty()) {
            var newPlayer = new OcApiPlayer();

            newPlayer.setId(id);
            newPlayer.setJoinTime(System.currentTimeMillis());
            return playerDao.save(newPlayer);
        }

        return res.get();
    }

}
