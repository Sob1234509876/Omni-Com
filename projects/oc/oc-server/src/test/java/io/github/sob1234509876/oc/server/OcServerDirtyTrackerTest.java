package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBulletInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.server.api.entity.OcApiEntity;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The dirty tracker: first sight back-fills the chunk and emits its frame, entity deltas surface as
 * add/remove markers per tick, bullets are filtered out, and removals are keyed for deletion.
 */
class OcServerDirtyTrackerTest {

    @Test
    @DisplayName("首次扫描回填现有实体并发出 chunk 帧，新实体在下一 tick 进入脏表")
    void subscriptionBackfillsAndTracks() {
        var fx = OcServerTestSupport.fixture();
        var first = fx.spawnAvatar(2, 2);

        fx.dirtyTracker.afterTick(fx.engine);

        var dirty = fx.dirtyTracker.drainDirty();
        var payload = (OcApiEntity) dirty.get("entity:" + OcServerEngineService.apiId(first.getId()));
        assertNotNull(payload);
        assertEquals("avatar", payload.getTypeName());
        assertEquals(2.5, payload.getX());

        var chunkFrame = fx.tickCollector.drainBroadcastFrames();
        assertEquals(1, chunkFrame.size());
        assertEquals("chunk", chunkFrame.get(0).get("event"));

        var changes = fx.tickCollector.drainEntityChanges(128);
        assertTrue(changes.stream().anyMatch(line -> "add".equals(line.get("kind"))
                && line.get("id").equals(OcServerEngineService.apiId(first.getId()))));

        var second = fx.spawnAvatar(3, 3);
        fx.dirtyTracker.afterTick(fx.engine);

        var added = (OcApiEntity) fx.dirtyTracker.drainDirty()
                .get("entity:" + OcServerEngineService.apiId(second.getId()));
        assertNotNull(added);
    }

    @Test
    @DisplayName("子弹增删不进脏表也不进推送行")
    void bulletsFilteredOut() {
        var fx = OcServerTestSupport.fixture();
        fx.spawnAvatar(2, 2);
        fx.dirtyTracker.afterTick(fx.engine);
        fx.dirtyTracker.drainDirty();
        fx.tickCollector.drainEntityChanges(128);

        var chunk = (OcEngineChunk) fx.engine.dimensions().get(0).loadChunk(0, 0);
        var bulletType = new OcEngineBullet("shell", "test bullet", 0L);
        var bullet = new OcEngineBulletInstance("i9001", bulletType);
        bullet.setX(2.5);
        bullet.setY(2.5);
        OcEngineChunkAccess.addBullet(chunk, bullet);
        OcEngineChunkAccess.removeBullet(chunk, bullet);

        fx.dirtyTracker.afterTick(fx.engine);

        var dirty = fx.dirtyTracker.drainDirty();
        assertFalse(dirty.containsKey("entity:9001"));
        assertTrue(dirty.isEmpty());

        var changes = fx.tickCollector.drainEntityChanges(128);
        assertTrue(changes.stream().noneMatch(line -> "shell".equals(line.get("typeName"))));
        assertTrue(fx.dirtyTracker.drainRemovals().isEmpty());
    }

    @Test
    @DisplayName("实体移除标记为待删除并发出 remove 变更行")
    void removalDetectedThroughDiff() {
        var fx = OcServerTestSupport.fixture();
        var avatar = fx.spawnAvatar(2, 2);
        fx.dirtyTracker.afterTick(fx.engine);
        fx.dirtyTracker.drainDirty();

        var chunk = (OcEngineChunk) fx.engine.dimensions().get(0).loadChunk(0, 0);
        chunk.getEntities().remove(avatar);
        fx.dirtyTracker.afterTick(fx.engine);

        assertTrue(fx.dirtyTracker.drainRemovals()
                .contains("entity:" + OcServerEngineService.apiId(avatar.getId())));
        assertTrue(fx.dirtyTracker.drainDirty().isEmpty());

        var changes = fx.tickCollector.drainEntityChanges(128);
        assertTrue(changes.stream().anyMatch(line -> "remove".equals(line.get("kind"))
                && line.get("id").equals(OcServerEngineService.apiId(avatar.getId()))));
    }

    @Test
    @DisplayName("同一 tick 内的区块间移动：删除与新增同时产生")
    void chunkCrossingProducesRemoveAndAdd() {
        var fx = OcServerTestSupport.fixture();
        var avatar = fx.spawnAvatar(2, 2);
        fx.dirtyTracker.afterTick(fx.engine);
        fx.dirtyTracker.drainDirty();
        fx.tickCollector.drainEntityChanges(128);

        var from = (OcEngineChunk) fx.engine.dimensions().get(0).loadChunk(0, 0);
        var to = (OcEngineChunk) fx.engine.dimensions().get(0).loadChunk(1, 0);
        from.getEntities().remove(avatar);
        avatar.setChunk(to);
        to.getEntities().add(avatar);

        fx.dirtyTracker.afterTick(fx.engine);

        assertTrue(fx.dirtyTracker.drainRemovals()
                .contains("entity:" + OcServerEngineService.apiId(avatar.getId())));
        assertTrue(fx.dirtyTracker.drainDirty()
                .containsKey("entity:" + OcServerEngineService.apiId(avatar.getId())));
    }

}
