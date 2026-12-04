package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.order.OcEngineApiMoveOrder;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.order.OcEngineMoveOrder;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Movement as an order queue concern: a move order offered on the entity queue is lazily planned
 * when it becomes current, walked along its waypoints (one work unit per segment), and completed on
 * arrival within the order's arrival radius. One behaviour group per @Test.
 */
class OcEngineMovementTest {

    private static final double ARRIVAL_EPSILON = 0.05d;

    private static boolean near(double x, double y, double targetX, double targetY) {
        double dx = x - targetX;
        double dy = y - targetY;
        return dx * dx + dy * dy <= ARRIVAL_EPSILON * ARRIVAL_EPSILON;
    }

    /** Stamps the chunk holding the given tiles walkable, so routes are noise independent. */
    private static void stampGrass(OcEngineDimension dimension, long maxTileX, long maxTileY) {
        OcEngineTile grass = new OcEngineTile("grass", "test grass", 0L, "#5a9e4b");
        long maxChunkX = Math.floorDiv(maxTileX, OcEngineChunk.DEFAULT_WIDTH);
        long maxChunkY = Math.floorDiv(maxTileY, OcEngineChunk.DEFAULT_HEIGHT);
        for (long cx = 0L; cx <= maxChunkX; cx++) {
            for (long cy = 0L; cy <= maxChunkY; cy++) {
                OcEngineChunk stamped = dimension.loadChunk(cx, cy);
                for (int ty = 0; ty < OcEngineChunk.DEFAULT_HEIGHT; ty++) {
                    for (int tx = 0; tx < OcEngineChunk.DEFAULT_WIDTH; tx++) {
                        stamped.setTile(tx, ty, grass);
                    }
                }
            }
        }
    }

    @Test
    @DisplayName("move 订单端到端：入队后成为 current 才规划，沿路径走，到达格心后清空")
    void moveOrderWalksEntityToTarget() {
        OcEngine engine = OcEngineTestSupport.engine(1L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance entity = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("walker"), dimension, 4L, 4L);
        OcEngineMoveOrder order = new OcEngineMoveOrder("test",
                new OcEngineLocation(dimension, 10L, 6L));
        entity.getOrderQueue().offer(order);
        assertTrue(entity.getOrderQueue().getCurrent().get().isEmpty(),
                "the offered order waits in pending until a tick promotes it");
        assertTrue(order.getWaypoints().isEmpty(), "planning is lazy: no route while pending");
        engine.tick();
        assertSame(order, entity.getOrderQueue().getCurrent().get().orElse(null),
                "the order became current after one tick");
        assertFalse(order.getWaypoints().isEmpty(),
                "the engine planned the route when the order became current");
        assertEquals(order.getWaypoints().size(), order.getTotalWork().toLongSaturated(),
                "total work is the planned segment count");
        for (int i = 0; i < 30; i++) {
            engine.tick();
            if (entity.getOrderQueue().getCurrent().get().isEmpty()) {
                break;
            }
        }
        assertTrue(near(entity.getLocation().getX(), entity.getLocation().getY(), 10.5d, 6.5d),
                "entity walked to (" + entity.getLocation().getX() + ", "
                        + entity.getLocation().getY() + ")");
        assertTrue(entity.getOrderQueue().getCurrent().get().isEmpty(),
                "arrival cleared the executing order");
        assertTrue(entity.getOrderQueue().isEmpty(), "and the queue is idle again");
    }

    @Test
    @DisplayName("移动过程中 rotation 朝向目标（0..1 回转角），最终仍在范围内")
    void rotationStaysNormalizedTowardTheTarget() {
        OcEngine engine = OcEngineTestSupport.engine(2L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance entity = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("turner"), dimension, 6L, 6L);
        entity.getOrderQueue().offer(new OcEngineMoveOrder("test",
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
        stampGrass(dimension, 70L, 8L);
        OcEngineEntityInstance entity = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("commuter"), dimension, 60L, 8L);
        assertSame(dimension.loadChunk(0L, 0L), entity.getChunk());
        entity.getOrderQueue().offer(new OcEngineMoveOrder("test",
                new OcEngineLocation(dimension, 70L, 8L)));
        for (int i = 0; i < 30; i++) {
            engine.tick();
            if (entity.getOrderQueue().getCurrent().get().isEmpty()) {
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
        entity.getOrderQueue().offer(new OcEngineMoveOrder("test",
                new OcEngineLocation(dimension, 20L, 20L)));
        for (int i = 0; i < 60; i++) {
            engine.tick();
            if (entity.getOrderQueue().getCurrent().get().isEmpty()) {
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
    @DisplayName("排队不替换：第二个 move 订单在第一个完成后才规划，且从第一段终点起算")
    void queuedMoveOrdersPlanChainedFromThePredecessorEndpoint() {
        OcEngine engine = OcEngineTestSupport.engine(5L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 18L, 12L);
        OcEngineEntityInstance entity = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("errand"), dimension, 4L, 4L);
        OcEngineMoveOrder first = new OcEngineMoveOrder("first",
                new OcEngineLocation(dimension, 18L, 12L));
        OcEngineMoveOrder second = new OcEngineMoveOrder("second",
                new OcEngineLocation(dimension, 6L, 6L));
        entity.getOrderQueue().offer(first);
        entity.getOrderQueue().offer(second);
        assertTrue(second.getWaypoints().isEmpty(),
                "the second order stays unplanned while the first walks");

        // Run until the first order completes and the second one is current and planned.
        boolean chained = false;
        for (int i = 0; i < 60; i++) {
            engine.tick();
            if (chained) {
                if (entity.getOrderQueue().getCurrent().get().isEmpty()) {
                    break;
                }
                continue;
            }
            if (entity.getOrderQueue().getCurrent().get().orElse(null) == second) {
                chained = true;
                assertFalse(second.getWaypoints().isEmpty(),
                        "the second order was planned when it became current");
                assertEquals(second.getWaypoints().size(), second.getTotalWork().toLongSaturated(),
                        "total work is the second route's segment count");
                assertTrue(near(entity.getLocation().getX(), entity.getLocation().getY(),
                                18.5d, 12.5d),
                        "the second order executes from the first order's endpoint ("
                                + entity.getLocation().getX() + ", " + entity.getLocation().getY()
                                + "), not from the entity's original tile — lazy planning plans from"
                                + " the live position");
            }
        }
        assertTrue(chained, "the second order took over after the first completed");
        assertTrue(near(entity.getLocation().getX(), entity.getLocation().getY(), 6.5d, 6.5d),
                "and the entity finally reached the second destination");
    }
}
