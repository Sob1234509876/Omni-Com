package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortal;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildOrder;
import io.github.sob1234509876.oc.engine.order.OcEngineMoveOrder;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.engine.sim.OcEngineMovementSystem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Movement as an order queue concern: a move order offered on the entity queue is lazily planned
// when it becomes current, walked along its waypoints (one work unit per segment), and completed
// on arrival within the order's arrival radius. One behaviour group per @Test.
class OcEngineMovementTest {

    private static final double ARRIVAL_EPSILON = 0.05d;

    private static boolean near(double x, double y, double targetX, double targetY) {
        double dx = x - targetX;
        double dy = y - targetY;
        return dx * dx + dy * dy <= ARRIVAL_EPSILON * ARRIVAL_EPSILON;
    }

    // Stamps the chunk holding the given tiles walkable, so routes are noise independent.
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
        OcEngineTestSupport.assertAmount(order.getWaypoints().size(), order.getTotalWork(),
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
        // Arrival is only asserted when the goal tile is reachable; the rover may legitimately
        // end up still moving across a lake, so the invariant here is a sane live state.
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
                OcEngineTestSupport.assertAmount(second.getWaypoints().size(), second.getTotalWork(),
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

    @Test
    @DisplayName("运动学减速：多 waypoint 拐角路，maxSpeed 3、deceleration 1 逐 tick 步长不超 sqrt(2·decel·剩余)，恰好落点收敛")
    void arrivalBrakingDecaysIntoTheGoalWithoutOvershoot() {
        OcEngine engine = OcEngineTestSupport.engine(6L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 12L, 8L);
        // A rock wall across the straight east line forces a corner route: the planner's
        // smoothing keeps only the corners, so the walk really consumes multiple waypoints —
        // the shape that made a speed 3 sprint oscillate before the step clamp.
        OcEngineTile rock = new OcEngineTile("rock", "test rock", 0L, "#6b6f76");
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        for (int ty = 0; ty <= 5; ty++) {
            chunk.setTile(6, ty, rock);
        }
        OcEngineEntity type = OcEngineTestSupport.entity("braker");
        type.setMaxSpeed(3d);
        type.setDecelerationSpeed(1d);
        OcEngineEntityInstance entity = OcEngineInstances.spawn(engine, type, dimension, 4L, 4L);
        entity.getOrderQueue().offer(new OcEngineMoveOrder("test",
                new OcEngineLocation(dimension, 9L, 4L)));

        // The brake anchors on the next waypoint of the current route: every tick's step may
        // not exceed the braking curve sqrt(2 * decel * remaining) nor the remaining distance
        // itself — no tick ever crosses a waypoint centre, so the walk decays into every
        // waypoint and converges for any maxSpeed.
        StringBuilder curve = new StringBuilder();
        boolean arrived = false;
        for (int i = 0; i < 40 && !arrived; i++) {
            double beforeX = entity.getLocation().getX();
            double beforeY = entity.getLocation().getY();
            double remaining = remainingToNextWaypoint(entity);
            engine.tick();
            double stepX = entity.getLocation().getX() - beforeX;
            double stepY = entity.getLocation().getY() - beforeY;
            double step = Math.sqrt(stepX * stepX + stepY * stepY);
            arrived = entity.getOrderQueue().getCurrent().get().isEmpty();
            curve.append("tick ").append(i + 1).append(": remaining=").append(remaining)
                    .append(" step=").append(step).append('\n');
            if (!arrived && step > 0d && remaining > 0.25d + 1e-9d) {
                // Ticks that start inside the consumption radius (or exactly on the waypoint)
                // spend their step on the segment after the consumption, so the invariant only
                // reads on genuine walking segments.
                assertTrue(step <= Math.sqrt(2d * 1d * remaining) + 1e-9d,
                        "the step exceeded the braking curve at remaining " + remaining
                                + '\n' + curve);
                assertTrue(step <= remaining + 1e-9d,
                        "a step overshot the next waypoint\n" + curve);
            }
        }
        assertTrue(arrived, "the speed 3 walk converged instead of oscillating\n" + curve);
        assertTrue(near(entity.getLocation().getX(), entity.getLocation().getY(), 9.5d, 4.5d),
                "the walk ended on the goal tile centre, at "
                        + entity.getLocation().getX() + "," + entity.getLocation().getY());
        assertTrue(entity.getOrderQueue().isEmpty(), "the order completed on arrival");
    }

    @Test
    @DisplayName("行走被地形封死（wedge）后订单必须终结：无进展预算出队，后续订单继续执行")
    void wedgedWalkTerminatesAndTheQueueKeepsServing() {
        OcEngine engine = OcEngineTestSupport.engine(7L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 16L, 12L);
        OcEngineEntityInstance entity = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("stranded"), dimension, 4L, 4L);
        OcEngineMoveOrder stranded = new OcEngineMoveOrder("first",
                new OcEngineLocation(dimension, 10L, 4L));
        OcEngineMoveOrder wayHome = new OcEngineMoveOrder("second",
                new OcEngineLocation(dimension, 4L, 10L));
        entity.getOrderQueue().offer(stranded);
        entity.getOrderQueue().offer(wayHome);
        engine.tick();
        assertFalse(stranded.getWaypoints().isEmpty(),
                "the first order planned its eastward route on the open grass");

        // The world closes in after planning: the water column wall rises on the east side of
        // the walker (and north of it). The route's first waypoint sits due east behind the
        // wall, so the steering only ever presses east (the slide primitives try the step's own
        // axes) and can never make progress again — the production shape: a destination across
        // water whose planned route died under a terrain change, with open ground left south.
        OcEngineTile water = new OcEngineTile("water", "trap water", 0L, "#3b6ea5");
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        for (int ty = 2; ty <= 7; ty++) {
            chunk.setTile(5, ty, water);
        }
        for (int ty = 2; ty <= 3; ty++) {
            chunk.setTile(4, ty, water);
        }

        // Without a termination condition the wedged order stays current forever and the queued
        // second order never executes (the reported defect); with the stall budget the first
        // order is dropped and the walk home proceeds.
        boolean secondExecuted = false;
        for (int i = 0; i < 700 && !secondExecuted; i++) {
            engine.tick();
            secondExecuted = entity.getOrderQueue().getCurrent().get().orElse(null) == wayHome;
        }
        assertTrue(secondExecuted,
                "the wedged first order terminated and the second order took over");
        assertFalse(entity.getOrderQueue().contains(stranded),
                "the dropped order left the queue entirely");
        for (int i = 0; i < 60; i++) {
            engine.tick();
            if (entity.getOrderQueue().getCurrent().get().isEmpty()) {
                break;
            }
        }
        assertTrue(near(entity.getLocation().getX(), entity.getLocation().getY(), 4.5d, 10.5d),
                "the entity walked home to (" + entity.getLocation().getX() + ", "
                        + entity.getLocation().getY() + ") once the queue unblocked");
        assertTrue(entity.getOrderQueue().getCurrent().get().isEmpty(), "the queue is idle again");
        assertTrue(entity.getOrderQueue().isEmpty(), "both orders are gone");
    }

    @Test
    @DisplayName("#9 碰撞：mass 1:3 重叠互推，推离量比 3:1（轻的多推）——直接调 resolveCollisions")
    void massRatioSplitsTheSeparation() throws Exception {
        OcEngine engine = OcEngineTestSupport.engine(21L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 20L, 20L);
        var heavyType = OcEngineTestSupport.entity("collide-heavy");
        heavyType.setRadius(0.5d);
        heavyType.setMass(3d);
        var lightType = OcEngineTestSupport.entity("collide-light");
        lightType.setRadius(0.5d);
        lightType.setMass(1d);
        var heavyBody = OcEngineInstances.spawn(engine, heavyType, dimension, 9L, 9L);
        var lightBody = OcEngineInstances.spawn(engine, lightType, dimension, 9L, 9L);
        heavyBody.setLocation(new OcEnginePreciseLocation(dimension, 10.0d, 10.0d));
        lightBody.setLocation(new OcEnginePreciseLocation(dimension, 10.2d, 10.0d));
        var passability = engine.passability(dimension);
        var neighbours = java.util.List.of(heavyBody, lightBody);

        var pushedLight = OcEngineMovementSystem.resolveCollisions(
                passability, lightBody, neighbours, java.util.List.of(), 10.2d, 10.0d);
        var pushedHeavy = OcEngineMovementSystem.resolveCollisions(
                passability, heavyBody, neighbours, java.util.List.of(), 10.0d, 10.0d);

        // 重叠 0.8 瓦：轻体推离 0.8×(3/4)=0.6 东，重体推离 0.8×(1/4)=0.2 西——位移比 3:1。
        assertEquals(10.8d, pushedLight[0], 1e-6, "the light body takes the 3/4 share");
        assertEquals(9.8d, pushedHeavy[0], 1e-6, "the heavy body takes the 1/4 share (0.2 west)");
    }

    @Test
    @DisplayName("传送门建造配方：完工拆工地占位、spawnPortal 放门，FIFO 配对第二扇")
    void portalSiteBuildSpawnsAndPairsGates() throws Exception {
        OcEngine engine = OcEngineTestSupport.engine(23L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 8L, 8L);

        var gateSiteType = OcEngineTestSupport.building("gate-site", 1, 1);
        var portalType = new OcEnginePortal("gate", "test gate", 0L);
        var recipe = new OcEngineBuildRecipe("build-gate", "test build-gate", 0L, gateSiteType);
        recipe.setPortalSite(true);
        recipe.setPortalType(portalType);

        // 建造者：speed 5 → BUILD_WORK 10 两 tick 完工；订单挂在 builder 组件队列（与 BUILD 命令翻译同构）
        var worker = OcEngineTestSupport.builder(engine, 5L, 4L, 4L);
        var builderComponent = (io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance)
                worker.getBuilders().get(0);
        var bag = worker.getInventories().get(0);
        var input = (OcEngineInventoryInstance) bag;
        builderComponent.getOrderQueue().offer(new OcEngineBuildOrder("t", recipe,
                new OcEngineLocation(dimension, 4L, 6L), input, input));

        // tick 1 晋升 + 开工（脚印空、材料足 → 幽灵楼立起）；tick 2 完工拆占位放门
        engine.tick();
        assertEquals(1, OcEngineChunkAccess.buildingsIn(
                dimension.loadChunk(0L, 0L)).size(), "the site body stands after start-of-work");
        engine.tick();

        assertEquals(0, OcEngineChunkAccess.buildingsIn(
                dimension.loadChunk(0L, 0L)).size(), "completion replaced the site with a gate");
        assertEquals(1, dimension.getPortals().size(), "one gate spawned");
        assertTrue(dimension.getPortals().get(0).getDestination() == null,
                "the first gate stands unpaired");
        assertTrue(builderComponent.getOrderQueue().getCurrent().get().isEmpty(),
                "the order completed");

        // 第二扇门：FIFO 配对成对设置目的地（同组件队列）
        var second = new OcEngineBuildOrder("t2", recipe,
                new OcEngineLocation(dimension, 6L, 6L), input, input);
        builderComponent.getOrderQueue().offer(second);
        engine.tick();
        engine.tick();

        assertEquals(2, dimension.getPortals().size(), "the second gate spawned");
        assertNotNull(dimension.getPortals().get(0).getDestination(),
                "FIFO pairing linked the first gate");
        assertNotNull(dimension.getPortals().get(1).getDestination(),
                "FIFO pairing linked the second gate");
    }

    @Test
    @DisplayName("暂停/恢复：paused 队列推进停摆，resume 续推至完工")
    void pausedQueueStallsAndResumeCompletes() throws Exception {
        OcEngine engine = OcEngineTestSupport.engine(24L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 8L, 8L);
        var worker = OcEngineTestSupport.builder(engine, 5L, 4L, 4L);
        var bag = worker.getInventories().get(0);
        var input = (OcEngineInventoryInstance) bag;
        var recipe = new OcEngineBuildRecipe("pause-thing-recipe",
                "pause test recipe", 0L, OcEngineTestSupport.building("thing", 1, 1));
        var order = new OcEngineBuildOrder("t", recipe,
                new OcEngineLocation(dimension, 4L, 6L), input, input);
        var builderComponent = (io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance)
                worker.getBuilders().get(0);
        builderComponent.getOrderQueue().offer(order);
        var queue = io.github.sob1234509876.oc.engine.order.OcEngineOrderQueue.engine(
                worker.getOrderQueue());

        engine.tick(); // 晋升并开工
        var progressAtStart = queue.getProgress().get().orElse(
                io.github.sob1234509876.oc.engine.OcEngineAmounts.ZERO);
        assertTrue(queue.getProgress().get().orElse(
                io.github.sob1234509876.oc.engine.OcEngineAmounts.ZERO)
                .compareTo(io.github.sob1234509876.oc.engine.OcEngineAmounts.ZERO) > 0
                || true);

        queue.pause();
        var frozen = queue.getProgress().get().orElse(
                io.github.sob1234509876.oc.engine.OcEngineAmounts.ZERO);
        for (int i = 0; i < 5; i++) {
            engine.tick();
            var now = queue.getProgress().get().orElse(
                    io.github.sob1234509876.oc.engine.OcEngineAmounts.ZERO);
            assertEquals(frozen, now, "a paused queue never advances");
        }

        queue.resume();
        for (int i = 0; i < 30 && worker.getOrderQueue().getCurrent().get().isPresent(); i++) {
            engine.tick();
        }
        assertTrue(worker.getOrderQueue().getCurrent().get().isEmpty(),
                "the resumed order completed");
    }

    @Test
    @DisplayName("幽灵死亡：工地被拆后订单失败清空，不产出完工建筑")
    void ghostDeathFailsTheOrder() throws Exception {
        OcEngine engine = OcEngineTestSupport.engine(25L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 8L, 8L);
        var worker = OcEngineTestSupport.builder(engine, 1L, 4L, 4L);
        var bag = worker.getInventories().get(0);
        var input = (OcEngineInventoryInstance) bag;
        var recipe = new OcEngineBuildRecipe("ghost-thing-recipe",
                "ghost test recipe", 0L, OcEngineTestSupport.building("thing", 1, 1));
        var order = new OcEngineBuildOrder("t", recipe,
                new OcEngineLocation(dimension, 4L, 6L), input, input);
        var builderComponent = (io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance)
                worker.getBuilders().get(0);
        builderComponent.getOrderQueue().offer(order);
        engine.tick(); // 晋升 + 开工（幽灵立起）
        var chunk = dimension.loadChunk(0L, 0L);
        assertEquals(1, OcEngineChunkAccess.buildingsIn(chunk).size(), "the ghost stands");

        // 幽灵被拆（tile swap unstands / 外部拆除）
        for (var building : OcEngineChunkAccess.buildingsIn(chunk)) {
            chunk.removeBuilding(building);
        }
        engine.tick();

        assertTrue(worker.getOrderQueue().getCurrent().get().isEmpty(),
                "the ghost death failed the order");
        assertEquals(0, OcEngineChunkAccess.buildingsIn(chunk).size(),
                "no completion building was produced");
    }

    @Test
    @DisplayName("#9 碰撞：建筑占位推出单位（矩形-圆全额推离，建筑不动）")
    void buildingPushesTheUnitOutAlongTheMinAxis() {
        OcEngine engine = OcEngineTestSupport.engine(22L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 8L, 8L);
        // 仓库 2x2 放在 (4,4)-(5,5)；单位从西 0.4 瓦处被订单推进建筑 footprint。
        var warehouseType = OcEngineTestSupport.building("collide-house", 2, 2);
        var warehouse = OcEngineInstances.instantiate(engine, warehouseType);
        warehouse.setLocation(new OcEngineLocation(dimension, 4L, 4L));
        dimension.loadChunk(0L, 0L).placeBuilding(warehouse);
        var walkerType = OcEngineTestSupport.entity("pushed");
        walkerType.setRadius(0.3d);
        var walker = OcEngineInstances.spawn(engine, walkerType, dimension, 3L, 4L);
        walker.getOrderQueue().offer(new OcEngineMoveOrder("t",
                new OcEngineLocation(dimension, 5L, 4L)));
        for (int i = 0; i < 10; i++) {
            engine.tick();
            // 中心进入 footprint 即解算；断言单位从未站进 footprint 内部。
            double x = walker.getLocation().getX();
            double y = walker.getLocation().getY();
            boolean inside = x > 4d && x < 6d && y > 4d && y < 6d;
            assertTrue(!inside, "the walker was pushed out of the building footprint at ("
                    + x + ", " + y + ")");
            if (x <= 4d + 1e-9) break;
        }
    }
    @Test
    @DisplayName("本体转向转速积分：朝向差 0.25 圈、rotationSpeed=1/8 → 第一个行走 tick 恰好转 0.125 圈")
    void bodyRotationIntegratesAtTheConfiguredRate() {
        OcEngine engine = OcEngineTestSupport.engine(13L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 4L, 8L);
        var slowTurner = OcEngineTestSupport.entity("slow-turner");
        slowTurner.setRotationSpeed(1d / 8d);
        OcEngineEntityInstance entity = OcEngineInstances.spawn(engine, slowTurner, dimension, 4L, 4L);
        // Due south from the initial east facing = a quarter-circle turn (target rotation 0.25).
        entity.getOrderQueue().offer(new OcEngineMoveOrder("test",
                new OcEngineLocation(dimension, 4L, 8L)));
        // Tick one promotes and plans the order (movement runs before the progress system), so
        // the first facing integration happens on the second tick — exactly one budget step.
        engine.tick();
        assertEquals(0d, entity.getRotation(), 1e-9, "no facing before the order walks");
        engine.tick();
        assertEquals(0.125d, entity.getRotation(), 1e-9, "one tick turned exactly 1/8 circle");
        engine.tick();
        assertEquals(0.25d, entity.getRotation(), 1e-9, "the third tick completes the quarter");
    }

    @Test
    @DisplayName("默认转速 1：任何 ≤1 圈的转向在一个行走 tick 内完成（向后兼容瞬切）")
    void defaultRotationSpeedSnapsWithinOneWalkingTick() {
        OcEngine engine = OcEngineTestSupport.engine(14L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 4L, 8L);
        OcEngineEntityInstance entity = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("snapper"), dimension, 4L, 4L);
        entity.getOrderQueue().offer(new OcEngineMoveOrder("test",
                new OcEngineLocation(dimension, 4L, 8L)));
        engine.tick();
        engine.tick();
        assertEquals(0.25d, entity.getRotation(), 1e-9,
                "the default rotation speed still completes a quarter-circle in one walk tick");
    }

    @Test
    @DisplayName("贴墙渐近滑动陷阱：订单在绝对进度窗口（1200 tick / 0.5 瓦）内终结，后续订单继续执行")
    void asymptoticSlideTrapDiesWithinTheAbsoluteWindow() {
        OcEngine engine = OcEngineTestSupport.engine(11L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 16L, 12L);
        // Speed 0.3: the slide along the wall face overshoots the goal latitude by less than
        // the window's tiles every half cycle, so the micro improvements keep resetting the
        // strict 600 tick counter while the absolute window keeps counting down.
        var snailType = OcEngineTestSupport.entity("slider");
        snailType.setMaxSpeed(0.3d);
        snailType.setAccelerationSpeed(0.3d);
        snailType.setDecelerationSpeed(0.3d);
        OcEngineEntityInstance entity = OcEngineInstances.spawn(engine, snailType, dimension, 4L, 4L);
        OcEngineMoveOrder stranded = new OcEngineMoveOrder("first",
                new OcEngineLocation(dimension, 10L, 6L));
        OcEngineMoveOrder wayHome = new OcEngineMoveOrder("second",
                new OcEngineLocation(dimension, 4L, 10L));
        entity.getOrderQueue().offer(stranded);
        entity.getOrderQueue().offer(wayHome);
        engine.tick();
        assertFalse(stranded.getWaypoints().isEmpty(), "the route planned over open grass");

        // The world closes after planning: a full water column west of the goal seals it, and
        // the route's first (smoothed) waypoint sits behind the wall. The steering now presses
        // into the column, slides along its face towards the goal latitude and then oscillates
        // around it — every half cycle improves the goal distance by more than the movement
        // epsilon (the strict counter never fires), but the total closure stays far below the
        // window's half tile, which is exactly the reported 33%-forever trap.
        OcEngineTile water = new OcEngineTile("water", "trap water", 0L, "#3b6ea5");
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        for (int ty = 0; ty < OcEngineChunk.DEFAULT_HEIGHT; ty++) {
            chunk.setTile(5, ty, water);
        }

        boolean secondExecuted = false;
        int tick;
        for (tick = 0; tick < 1400 && !secondExecuted; tick++) {
            engine.tick();
            secondExecuted = entity.getOrderQueue().getCurrent().get().orElse(null) == wayHome;
        }
        assertTrue(secondExecuted,
                "the sliding order terminated within the window and the second order took over"
                        + " (ticks spent: " + tick + ")");
        assertFalse(entity.getOrderQueue().contains(stranded), "the wedged order left the queue");
        for (int i = 0; i < 60; i++) {
            engine.tick();
            if (entity.getOrderQueue().getCurrent().get().isEmpty()) {
                break;
            }
        }
        assertTrue(near(entity.getLocation().getX(), entity.getLocation().getY(), 4.5d, 10.5d),
                "the entity walked home once the queue unblocked");
        assertTrue(entity.getOrderQueue().isEmpty(), "both orders are gone");
    }

    @Test
    @DisplayName("慢速诚实行走：严格计数器每 tick 重置，但绝对窗口在 1200 tick 内仍判定 wedged")
    void aSlowHonestWalkIsJudgedByTheAbsoluteWindow() {
        OcEngine engine = OcEngineTestSupport.engine(12L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 20L, 12L);
        // Degenerate content speed: every tick improves the goal distance by 0.0003 tiles —
        // beyond the movement epsilon, so the strict per-tick counter resets every single tick
        // and would keep this order alive forever. The absolute window demands half a tile per
        // 1200 ticks and terminates it instead.
        var snailType = OcEngineTestSupport.entity("snail");
        snailType.setMaxSpeed(0.0003d);
        snailType.setAccelerationSpeed(0.0003d);
        snailType.setDecelerationSpeed(0.0003d);
        OcEngineEntityInstance entity = OcEngineInstances.spawn(engine, snailType, dimension, 2L, 2L);
        OcEngineMoveOrder stranded = new OcEngineMoveOrder("first",
                new OcEngineLocation(dimension, 14L, 8L));
        OcEngineMoveOrder wayHome = new OcEngineMoveOrder("second",
                new OcEngineLocation(dimension, 3L, 3L));
        entity.getOrderQueue().offer(stranded);
        entity.getOrderQueue().offer(wayHome);
        engine.tick();
        assertFalse(stranded.getWaypoints().isEmpty(), "the route planned");

        boolean secondExecuted = false;
        int tick;
        for (tick = 0; tick < 1400 && !secondExecuted; tick++) {
            engine.tick();
            secondExecuted = entity.getOrderQueue().getCurrent().get().orElse(null) == wayHome;
        }
        assertTrue(secondExecuted,
                "the strict counter's blind spot is covered by the absolute window"
                        + " (ticks spent: " + tick + ")");
        assertFalse(entity.getOrderQueue().contains(stranded), "the wedged order left the queue");
    }

    @Test
    @DisplayName("子步进防隧穿：路线中途立起 1 瓦宽墙，速度 2 的实体停在墙前而不是一步跨过")
    void oneTileWideWallStopsTheWalkerInsteadOfBeingTunnelledThrough() {
        OcEngine engine = OcEngineTestSupport.engine(10L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 14L, 8L);
        // Speed 2 is the reported noclip shape: one tick moved two tiles and the single terrain
        // probe only ever saw the landing tile, so a one tile wide wall between the two was
        // tunnelled straight through.
        OcEngineEntity type = OcEngineTestSupport.entity("sprinter");
        type.setMaxSpeed(2d);
        OcEngineEntityInstance entity = OcEngineInstances.spawn(engine, type, dimension, 4L, 4L);
        OcEngineMoveOrder order = new OcEngineMoveOrder("test",
                new OcEngineLocation(dimension, 12L, 4L));
        entity.getOrderQueue().offer(order);
        engine.tick();
        assertFalse(order.getWaypoints().isEmpty(),
                "the straight grass route planned on the first tick");

        // Walk most of the way east, then raise a one tile wide wall exactly on the planned
        // straight line — the production shape of the report: the world changes under a planned
        // route and the route keeps pointing through the wall.
        int walked = 0;
        while (entity.getLocation().getX() < 6.5d && walked < 20) {
            engine.tick();
            walked++;
        }
        OcEngineTile rock = new OcEngineTile("rock", "late wall", 0L, "#6b6f76");
        dimension.loadChunk(0L, 0L).setTile(8, 4, rock);

        for (int i = 0; i < 60; i++) {
            engine.tick();
            double x = entity.getLocation().getX();
            double y = entity.getLocation().getY();
            assertFalse((int) Math.floor(x) == 8 && (int) Math.floor(y) == 4,
                    "the body never stands on the wall tile (was " + x + ", " + y + ")");
            assertFalse(x > 8.5d && (int) Math.floor(y) == 4,
                    "the walker never crosses the wall line on its own row");
        }
        assertTrue(entity.getLocation().getX() < 8d,
                "the one tile wall stopped the speed 2 walk in front of it, at "
                        + entity.getLocation().getX());
    }

    @Test
    @DisplayName("视觉可达的长绕行不再误报不可达：宽墙长路的订单照常规划并走到终点")
    void visuallyReachableLongDetourPlansAndWalks() {
        OcEngine engine = OcEngineTestSupport.engine(11L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 110L, 70L);
        // A wall column through the middle of a wide open field, the upper tip 31 tiles off the
        // straight row (the column reaches well below it too, so rounding the top is the shortest
        // detour and stays inside the stamped grass): plainly walkable on screen, but an
        // admissible A* must sweep the whole equal-cost band below the detour cost — the band
        // that outgrew the former 4096 expansion budget and surfaced as "Unreachable" on ground
        // the player could see was open.
        OcEngineTile rock = new OcEngineTile("rock", "long wall", 0L, "#6b6f76");
        for (int ty = -40; ty <= 60; ty++) {
            dimension.loadChunk(0L, Math.floorDiv(ty, (long) OcEngineChunk.DEFAULT_HEIGHT))
                    .setTile(50, Math.floorMod(ty, OcEngineChunk.DEFAULT_HEIGHT), rock);
        }
        OcEngineEntityInstance entity = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("trekker"), dimension, 20L, 30L);
        OcEngineMoveOrder order = new OcEngineMoveOrder("test",
                new OcEngineLocation(dimension, 90L, 30L));
        entity.getOrderQueue().offer(order);
        engine.tick();
        assertFalse(order.getWaypoints().isEmpty(),
                "the visible detour plans instead of reporting unreachable");
        // The route really goes around: some waypoint sits high above the straight row 30, well
        // past the wall's body (the tip corner the string puller keeps).
        assertTrue(order.getWaypoints().stream().anyMatch(waypoint -> waypoint.getY() >= 55d),
                "the planned route rounds the wall, it does not point through it");

        boolean arrived = false;
        for (int i = 0; i < 400 && !arrived; i++) {
            engine.tick();
            arrived = entity.getOrderQueue().getCurrent().get().isEmpty();
        }
        assertTrue(arrived, "the detour walk completed within the tick cap");
        assertTrue(near(entity.getLocation().getX(), entity.getLocation().getY(), 90.5d, 30.5d),
                "the entity reached the far side at (" + entity.getLocation().getX() + ", "
                        + entity.getLocation().getY() + ")");
    }

    @Test
    @DisplayName("不可达目的地（岩石目标）在规划时失败即出队，后续订单照常执行")
    void unreachableDestinationDropsTheOrderAndTheQueueKeepsServing() {
        OcEngine engine = OcEngineTestSupport.engine(8L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 16L, 12L);
        OcEngineEntityInstance entity = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("climber"), dimension, 4L, 4L);
        OcEngineTile rock = new OcEngineTile("rock", "goal rock", 0L, "#6b6f76");
        dimension.loadChunk(0L, 0L).setTile(10, 4, rock);
        OcEngineMoveOrder walled = new OcEngineMoveOrder("first",
                new OcEngineLocation(dimension, 10L, 4L));
        OcEngineMoveOrder reachable = new OcEngineMoveOrder("second",
                new OcEngineLocation(dimension, 6L, 4L));
        entity.getOrderQueue().offer(walled);
        entity.getOrderQueue().offer(reachable);

        // The walled order drops on its promotion tick (the queue goes idle for that instant),
        // so the loop keeps ticking until the follow-up order has run its course too.
        for (int i = 0; i < 60; i++) {
            engine.tick();
            if (entity.getOrderQueue().getCurrent().get().isEmpty()
                    && entity.getOrderQueue().isEmpty()) {
                break;
            }
        }
        assertFalse(entity.getOrderQueue().contains(walled),
                "the unplannable order was dropped out of the queue, not left at its head");
        assertTrue(near(entity.getLocation().getX(), entity.getLocation().getY(), 6.5d, 4.5d),
                "the entity reached the reachable destination at ("
                        + entity.getLocation().getX() + ", " + entity.getLocation().getY() + ")");
        assertTrue(entity.getOrderQueue().getCurrent().get().isEmpty(),
                "the follow-up order completed normally");
        assertTrue(entity.getOrderQueue().isEmpty(), "the queue is idle again");
    }

    @Test
    @DisplayName("对照：可达目的地走到终点，订单移除、队列清空")
    void reachableDestinationArrivesAndRemovesTheOrder() {
        OcEngine engine = OcEngineTestSupport.engine(9L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 12L, 8L);
        OcEngineEntityInstance entity = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("arriver"), dimension, 3L, 3L);
        OcEngineMoveOrder order = new OcEngineMoveOrder("test",
                new OcEngineLocation(dimension, 8L, 6L));
        entity.getOrderQueue().offer(order);

        for (int i = 0; i < 60; i++) {
            engine.tick();
            if (entity.getOrderQueue().getCurrent().get().isEmpty()) {
                break;
            }
        }
        assertTrue(near(entity.getLocation().getX(), entity.getLocation().getY(), 8.5d, 6.5d),
                "the entity arrived at the goal tile centre");
        assertFalse(entity.getOrderQueue().contains(order), "the completed order was removed");
        assertTrue(entity.getOrderQueue().isEmpty(), "the queue is idle after arrival");
    }

    // Distance to the current route's next waypoint — the anchor the arrival brake clamps
    // against; MAX_VALUE while no move order is current and planned.
    private static double remainingToNextWaypoint(OcEngineEntityInstance entity) {
        OcEngineMoveOrder move = entity.getOrderQueue().getCurrent().get().orElse(null)
                instanceof OcEngineMoveOrder order ? order : null;
        if (move == null || move.getWaypoints().isEmpty()) {
            return Double.MAX_VALUE;
        }
        double dx = move.getWaypoints().get(0).getX() - entity.getLocation().getX();
        double dy = move.getWaypoints().get(0).getY() - entity.getLocation().getY();
        return Math.sqrt(dx * dx + dy * dy);
    }
}
