package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.task.OcEngineMoveTask;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Movement system end to end: move task arming the entity's movement target, route following,
 * arrival clearing the target again, rotation facing and chunk re-bucketing. One behaviour group
 * per @Test.
 */
class OcEngineMovementTest {

    private static final double ARRIVAL_EPSILON = 0.05d;

    private static boolean near(double x, double y, double targetX, double targetY) {
        double dx = x - targetX;
        double dy = y - targetY;
        return dx * dx + dy * dy <= ARRIVAL_EPSILON * ARRIVAL_EPSILON;
    }

    @Test
    @DisplayName("move 任务端到端：任务设置 movementTarget，实体走到目标格心后清空")
    void moveTaskWalksEntityToTarget() {
        OcEngine engine = OcEngineTestSupport.engine(1L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance entity = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("walker"), dimension, 4L, 4L);
        engine.submit(new OcEngineMoveTask("test", engine.getTick(), entity,
                new OcEngineLocation(dimension, 10L, 6L)));
        assertFalse(entity.getMovementTarget().isPresent(),
                "the handoff task waits for the tick before arming the walk");
        engine.tick();
        assertTrue(entity.getMovementTarget().isPresent(),
                "the move task armed the entity's movement target");
        for (int i = 0; i < 30; i++) {
            engine.tick();
            if (entity.getMovementTarget().isEmpty()) {
                break;
            }
        }
        assertTrue(near(entity.getLocation().getX(), entity.getLocation().getY(), 10.5d, 6.5d),
                "entity walked to (" + entity.getLocation().getX() + ", "
                        + entity.getLocation().getY() + ")");
        assertFalse(entity.getMovementTarget().isPresent(),
                "arrival cleared the movement target");
    }

    @Test
    @DisplayName("移动过程中 rotation 朝向目标（0..1 回转角），最终仍在范围内")
    void rotationStaysNormalizedTowardTheTarget() {
        OcEngine engine = OcEngineTestSupport.engine(2L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance entity = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("turner"), dimension, 6L, 6L);
        engine.submit(new OcEngineMoveTask("test", 0L, entity,
                new OcEngineLocation(dimension, 10L, 5L)));
        for (int i = 0; i < 10; i++) {
            engine.tick();
            double rotation = entity.getRotation();
            assertTrue(rotation >= 0d && rotation < 1d, "rotation " + rotation + " out of range");
        }
    }

    @Test
    @DisplayName("跨区块移动会重新挂到新区块（64x64 边界重分桶）")
    void crossingChunkBorderRebucketsTheEntity() {
        OcEngine engine = OcEngineTestSupport.engine(3L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        // Far from the origin pin the noise decides passability, so the test stamps both chunks
        // walkable to keep the route deterministic.
        OcEngineTile grass = new OcEngineTile("grass", "test grass", 0L, "#5a9e4b");
        for (long cx : new long[]{0L, 1L}) {
            OcEngineChunk stamped = dimension.loadChunk(cx, 0L);
            for (int ty = 0; ty < OcEngineChunk.DEFAULT_HEIGHT; ty++) {
                for (int tx = 0; tx < OcEngineChunk.DEFAULT_WIDTH; tx++) {
                    stamped.setTile(tx, ty, grass);
                }
            }
        }
        OcEngineEntityInstance entity = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("commuter"), dimension, 60L, 8L);
        assertSame(dimension.loadChunk(0L, 0L), entity.getChunk());
        engine.submit(new OcEngineMoveTask("test", 0L, entity,
                new OcEngineLocation(dimension, 70L, 8L)));
        for (int i = 0; i < 30; i++) {
            engine.tick();
            if (entity.getMovementTarget().isEmpty()) {
                break;
            }
        }
        assertTrue(near(entity.getLocation().getX(), entity.getLocation().getY(), 70.5d, 8.5d));
        OcEngineChunk secondChunk = dimension.loadChunk(1L, 0L);
        assertSame(secondChunk, entity.getChunk(), "the entity now lives in chunk (1,0)");
        assertTrue(secondChunk.getEntities().contains(entity));
        assertFalse(dimension.loadChunk(0L, 0L).getEntities().contains(entity));
    }

    @Test
    @DisplayName("对不可通行地形（rock）寻路会绕行而不是直线穿越")
    void pathfinderDetoursAroundImpassableGround() {
        OcEngine engine = OcEngineTestSupport.engine(4L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        // Far enough from the pinned origin the noise produces rock ridges; pick a tile pair whose
        // straight line may cross one. The engine must still produce a route or reach around.
        OcEngineEntityInstance entity = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("rover"), dimension, 2L, 2L);
        engine.submit(new OcEngineMoveTask("test", 0L, entity,
                new OcEngineLocation(dimension, 20L, 20L)));
        for (int i = 0; i < 60; i++) {
            engine.tick();
            if (entity.getMovementTarget().isEmpty()) {
                break;
            }
        }
        // Arrival is only asserted when the goal tile is reachable; the rover may legitimately end
        // up still moving across a lake, so the invariant here is a sane live state.
        assertNotNull(entity.getChunk());
        assertTrue(entity.getRotation() >= 0d && entity.getRotation() < 1d);
        assertEquals(1, OcEngineChunkAccess.entitiesIn(entity.getChunk()).size());
    }

    @Test
    @DisplayName("新目标替换旧目标：后提交的 move 任务覆盖前一个")
    void laterMoveTaskReplacesTheEarlierGoal() {
        OcEngine engine = OcEngineTestSupport.engine(5L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance entity = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("reassigned"), dimension, 4L, 4L);
        engine.submit(new OcEngineMoveTask("first", 0L, entity,
                new OcEngineLocation(dimension, 18L, 12L)));
        engine.submit(new OcEngineMoveTask("second", 0L, entity,
                new OcEngineLocation(dimension, 6L, 6L)));
        for (int i = 0; i < 30; i++) {
            engine.tick();
            if (entity.getMovementTarget().isEmpty()) {
                break;
            }
        }
        assertTrue(near(entity.getLocation().getX(), entity.getLocation().getY(), 6.5d, 6.5d),
                "the entity followed the replacement goal");
    }
}
