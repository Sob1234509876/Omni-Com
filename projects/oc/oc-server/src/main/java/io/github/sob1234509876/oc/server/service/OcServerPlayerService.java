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
//
// The first sight is also the opening base moment: staging the base spawn (player entity plus
// warehouse with supplies) happens here so every private surface — reads and commands alike —
// provisions through one hook. Idempotency rides the persistent baseSpawned flag: a record
// created before the field existed reads false and still gets its base.
@Data
@NoArgsConstructor
@RequiredArgsConstructor
@Service
public class OcServerPlayerService {

    @NonNull
    private OcApiPlayerDao playerDao;

    @NonNull
    private OcServerEngineService ocServerEngineService;

    public @NonNull OcApiPlayer currentPlayer(@NonNull OsaApiUser me) {
        var id = Long.parseLong(me.getUsername());
        var res = playerDao.findById(id);

        if (res.isEmpty()) {
            var newPlayer = new OcApiPlayer();

            newPlayer.setId(id);
            newPlayer.setJoinTime(System.currentTimeMillis());
            // Stage first, flag second: a crash between the two costs nothing while the world
            // is not restored anyway, and the reverse order could lock a player out of a base.
            ocServerEngineService.stageOpeningBase(newPlayer);
            newPlayer.setBaseSpawned(true);
            return playerDao.save(newPlayer);
        }

        var player = res.get();

        if (!player.isBaseSpawned()) {
            ocServerEngineService.stageOpeningBase(player);
            player.setBaseSpawned(true);
            playerDao.save(player);
            return player;
        }

        discoverEntityId(player);
        return player;
    }

    // The spawn task claims the entity in the engine's in-memory owner map only — no Mongo
    // writes from the engine thread — so the first read after the spawn discovers the entity id
    // and persists it onto the record (the /private/oc/player/entity data source).
    private void discoverEntityId(@NonNull OcApiPlayer player) {
        if (player.getEntityId() != null)
            return;

        var entityId = ocServerEngineService.ownedEntityIdOf(player.getId());
        if (entityId != null) {
            player.setEntityId(entityId);
            playerDao.save(player);
        }
    }

}
