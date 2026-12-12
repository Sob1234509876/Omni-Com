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

        // Always offer the staging hook: the engine side decides from actual evidence (a
        // persisted entity id or a live owner claim) whether anything is missing, so a record
        // stuck at baseSpawned=true without a live entity — a failed spawn, or an old process
        // that took the tick loop down — still gets its opening base. The flag flip is local
        // bookkeeping; the save only happens when something actually changed.
        ocServerEngineService.stageOpeningBase(player);

        var dirty = false;

        if (!player.isBaseSpawned()) {
            player.setBaseSpawned(true);
            dirty = true;
        }

        if (player.getEntityId() == null) {
            var entityId = ocServerEngineService.ownedEntityIdOf(player.getId());
            if (entityId != null) {
                player.setEntityId(entityId);
                dirty = true;
            }
        }

        if (dirty)
            playerDao.save(player);

        return player;
    }

}
