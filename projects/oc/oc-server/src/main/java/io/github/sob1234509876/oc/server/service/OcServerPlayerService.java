package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayer;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayerDao;
import io.github.sob1234509876.osa.api.OsaApiUser;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

// The authenticated principal only carries the OSA user id; the player's full OC extension record
// (OcServerApiPlayer) is resolved here on demand and lazily created on first sight, so controllers hand
// the business services a complete player again.
//
// The first sight is also the opening base moment: staging the base spawn (player entity plus
// warehouse with supplies) happens here so every private surface — reads and commands alike —
// provisions through one hook. Idempotency rides the persistent baseSpawned flag: a record
// created before the field existed reads false and still gets its base.
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerPlayerService {

    @NonNull
    private OcServerApiPlayerDao playerDao;

    @NonNull
    private OcServerEngineService ocServerEngineService;

    public @NonNull OcServerApiPlayer currentPlayer(@NonNull OsaApiUser me) {
        var id = Long.parseLong(me.getUsername());
        var res = playerDao.findById(id);

        if (res.isEmpty()) {
            var newPlayer = new OcServerApiPlayer();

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

        // A live body the record names but whose claim was lost (a deleted-and-recreated record,
        // a mint interrupted between the claim write and the record save) is rebound here instead
        // of being left uncommandable: stageOpeningBase's own gate early-returns on the live
        // body, so without the rebind the account would keep a body it cannot command while the
        // next login minted a second one beside it.
        if (player.getEntityId() != null
                && ocServerEngineService.ownedEntityIdOf(player.getId()) == null) {
            ocServerEngineService.reclaimRecordedBody(player.getId(), player.getEntityId());
        }

        var dirty = false;

        if (!player.isBaseSpawned()) {
            player.setBaseSpawned(true);
            dirty = true;
        }

        // The live owner claim outranks the persisted id: instance ids re-mint across restarts,
        // so a stale persisted avatar id can name somebody else's restored unit. A re-grounded
        // player's record follows its new body.
        var liveEntityId = ocServerEngineService.ownedEntityIdOf(player.getId());

        if (liveEntityId != null && liveEntityId > 0 && !liveEntityId.equals(player.getEntityId())) {
            player.setEntityId(liveEntityId);
            dirty = true;
        }

        if (dirty)
            playerDao.save(player);

        return player;
    }

}
