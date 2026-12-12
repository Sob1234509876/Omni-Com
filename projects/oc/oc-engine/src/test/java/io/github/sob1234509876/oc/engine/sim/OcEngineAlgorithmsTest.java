package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEnginePreciseLocation;
import io.github.sob1234509876.oc.engine.OcEngineTestSupport;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

// The ported algorithm library on its own: deterministic random, seeded value noise, the A*
// finder with string pulling, the grid spatial index and the formation planner. One behaviour
// group per @Test.
class OcEngineAlgorithmsTest {

    @Test
    @DisplayName("确定性随机：同种子序列相同、nextInt 有界、状态可保存恢复")
    void deterministicRandomIsReplayable() {
        OcEngineDeterministicRandom first = new OcEngineDeterministicRandom(42L);
        OcEngineDeterministicRandom second = new OcEngineDeterministicRandom(42L);
        for (int i = 0; i < 100; i++) {
            assertEquals(first.nextLong(), second.nextLong());
        }
        int bounded = first.nextInt(10);
        assertTrue(bounded >= 0 && bounded < 10);
        assertThrowsOnBadBound(first);
        OcEngineDeterministicRandom streamA = OcEngineDeterministicRandom.forStream(7L, "terrain");
        OcEngineDeterministicRandom streamB = OcEngineDeterministicRandom.forStream(7L, "scatter");
        assertNotEquals(streamA.nextLong(), streamB.nextLong(),
                "named streams of one seed diverge");
        OcEngineDeterministicRandom saved = new OcEngineDeterministicRandom(0L);
        saved.nextLong();
        long state = saved.state();
        long expected = saved.nextLong();
        saved.setState(state);
        assertEquals(expected, saved.nextLong());
        assertNotNull(first.fork(1L));
        assertFalse(first.chance(0f));
    }

    private void assertThrowsOnBadBound(OcEngineDeterministicRandom random) {
        try {
            random.nextInt(0);
            fail("a zero bound must throw");
        } catch (IllegalArgumentException expected) {
            // documented behaviour
        }
    }

    @Test
    @DisplayName("种子化噪声：同种子同图块、不同种子不同图块、原点周边保证为陆地")
    void noiseIsSeededAndPinsTheOrigin() {
        OcEngineNoiseChunkGenerator a = new OcEngineNoiseChunkGenerator(11L);
        OcEngineNoiseChunkGenerator b = new OcEngineNoiseChunkGenerator(11L);
        OcEngineNoiseChunkGenerator c = new OcEngineNoiseChunkGenerator(12L);
        assertEquals(a.tileFor(7, 9).getNameKey(), b.tileFor(7, 9).getNameKey());
        int differences = 0;
        for (int x = 0; x < 40; x++) {
            for (int y = 0; y < 40; y++) {
                if (!a.tileFor(x, y).getNameKey().equals(c.tileFor(x, y).getNameKey())) {
                    differences++;
                }
            }
        }
        assertTrue(differences > 0, "the seed must shape the landscape");
        assertTrue(a.isLand(0, 0), "the origin blend pins the starting area above the sea line");
        assertEquals(a.tileFor(1, 1), a.tileFor(1, 1), "tiles are value objects");
    }

    @Test
    @DisplayName("A* 寻路：开阔地直线到达、绕墙、字符串拉直、起点即终点为空路径")
    void pathFinderFindsRoutesAndDetours() {
        OcEnginePathFinder.OcEnginePassability open = new OcEnginePathFinder.OcEnginePassability() {
            @Override
            public boolean passable(int x, int y) {
                return true;
            }

            @Override
            public double cost(int x, int y) {
                return 1d;
            }
        };
        OcEnginePathFinder finder = new OcEnginePathFinder(open);
        Optional<List<long[]>> straight = finder.findPath(0, 0, 5, 5);
        assertTrue(straight.isPresent());
        long[] last = straight.get().get(straight.get().size() - 1);
        assertEquals(5L, last[0]);
        assertEquals(5L, last[1]);
        // String pulling keeps the corners: start plus goal for a straight line.
        assertEquals(2, straight.get().size());
        assertEquals(0L, straight.get().get(0)[0]);
        assertEquals(0L, straight.get().get(0)[1]);
        assertTrue(finder.hasLineOfSight(0, 0, 5, 5));

        // A wall column at x == 3 spanning y -3..3 forces a detour that stays on passable tiles.
        OcEnginePathFinder.OcEnginePassability walled = new OcEnginePathFinder.OcEnginePassability() {
            @Override
            public boolean passable(int x, int y) {
                return x != 3 || y < -3 || y > 3;
            }

            @Override
            public double cost(int x, int y) {
                return 1d;
            }
        };
        OcEnginePathFinder walledFinder = new OcEnginePathFinder(walled);
        Optional<List<long[]>> detour = walledFinder.findPath(0, 0, 6, 0);
        assertTrue(detour.isPresent());
        List<long[]> tiles = detour.get();
        assertEquals(6L, tiles.get(tiles.size() - 1)[0]);
        assertEquals(0L, tiles.get(tiles.size() - 1)[1]);
        for (long[] tile : tiles) {
            assertTrue(walled.passable((int) tile[0], (int) tile[1]), "route stays walkable");
        }
        Optional<List<long[]>> walledIn = walledFinder.findPath(1, 0, 3, 0);
        assertTrue(walledIn.isEmpty(), "the goal tile itself is impassable and fenced in");
        assertEquals(0, finder.findPath(2, 2, 2, 2).orElseThrow().size(),
                "start equals goal: nothing to walk");
    }

    @Test
    @DisplayName("长绕行不再误报不可达：宽墙远绕的开阔地长路在预算内找到，旧 4096 预算同图放弃")
    void longDetourAroundAWideWallPlansWithinBudget() {
        OcEnginePathFinder.OcEnginePassability walled = new OcEnginePathFinder.OcEnginePassability() {
            @Override
            public boolean passable(int x, int y) {
                return x != 150 || y < -120 || y > 120;
            }

            @Override
            public double cost(int x, int y) {
                return 1d;
            }
        };
        OcEnginePathFinder finder = new OcEnginePathFinder(walled);
        Optional<List<long[]>> detour = finder.findPath(0, 0, 300, 0);
        assertTrue(detour.isPresent(),
                "the detour over the wall tip is plain open ground: no false unreachable");
        List<long[]> tiles = detour.get();
        assertEquals(300L, tiles.get(tiles.size() - 1)[0]);
        assertEquals(0L, tiles.get(tiles.size() - 1)[1]);
        for (long[] tile : tiles) {
            assertTrue(walled.passable((int) tile[0], (int) tile[1]), "route stays walkable");
        }

        // The diagnosis pin: admissible A* must expand every tile whose cost-plus-heuristic sits
        // below the optimal detour cost before it reaches the goal, and on a walk this long that
        // band alone is tens of thousands of tiles — far past the former 4096 expansion budget,
        // which is why long walks surfaced as "Unreachable" on ground any player could see was
        // open.
        assertTrue(new OcEnginePathFinder(walled, 1.0d, 4096).findPath(0, 0, 300, 0).isEmpty(),
                "the tight legacy budget still gives up here — the budget stays the guard");
    }

    @Test
    @DisplayName("对角夹缝可走：两障碍间的对角缝与 steering 中心规则一致，不再误报不可达")
    void diagonalGapBetweenTwoObstaclesStaysWalkable() {
        OcEnginePathFinder.OcEnginePassability squeeze = new OcEnginePathFinder.OcEnginePassability() {
            @Override
            public boolean passable(int x, int y) {
                // Only (1,0) and (0,1) are blocked: the diagonal (0,0) -> (1,1) squeezes between
                // them, exactly what the centre rule walker steps through without ever standing
                // on either blocked tile.
                return !(x == 1 && y == 0) && !(x == 0 && y == 1);
            }

            @Override
            public double cost(int x, int y) {
                return 1d;
            }
        };
        OcEnginePathFinder finder = new OcEnginePathFinder(squeeze);
        Optional<List<long[]>> through = finder.findPath(0, 0, 1, 1);
        assertTrue(through.isPresent(),
                "the diagonal gap is walkable for the centre rule body, the search plans it");
        assertEquals(1L, through.get().get(through.get().size() - 1)[0]);
        assertEquals(1L, through.get().get(through.get().size() - 1)[1]);
    }

    @Test
    @DisplayName("预算用尽按不可达放弃（爆炸护栏）：极小预算的同图绕行返回空")
    void exhaustedBudgetGivesUpLikeUnreachable() {
        OcEnginePathFinder.OcEnginePassability walled = new OcEnginePathFinder.OcEnginePassability() {
            @Override
            public boolean passable(int x, int y) {
                return x != 3 || y < -3 || y > 3;
            }

            @Override
            public double cost(int x, int y) {
                return 1d;
            }
        };
        OcEnginePathFinder finder = new OcEnginePathFinder(walled, 1.0d, 8);
        assertTrue(finder.findPath(0, 0, 6, 0).isEmpty(),
                "a budget too small for the detour answers empty, like unreachable");
    }

    @Test
    @DisplayName("网格空间索引：inRadius 邻域查询、nearest 过滤、update/remove")
    void spatialIndexBucketsQueries() {
        OcEngine engine = OcEngineTestSupport.engine(1L);
        OcEngineGridSpatialIndex index = new OcEngineGridSpatialIndex(8d);
        OcEngineEntityInstance a = OcEngineInstances.instantiate(engine,
                OcEngineTestSupport.entity("a"));
        OcEngineEntityInstance b = OcEngineInstances.instantiate(engine,
                OcEngineTestSupport.entity("b"));
        OcEngineEntityInstance far = OcEngineInstances.instantiate(engine,
                OcEngineTestSupport.entity("far"));
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        a.setLocation(new OcEnginePreciseLocation(dimension, 0d, 0d));
        b.setLocation(new OcEnginePreciseLocation(dimension, 1d, 0d));
        far.setLocation(new OcEnginePreciseLocation(dimension, 100d, 100d));
        index.insert(a);
        index.insert(b);
        index.insert(far);
        assertEquals(3, index.getSize());
        assertEquals(2, index.inRadius(0.5d, 0.5d, 1.5d).size());
        assertNull(index.nearest(0d, 0d, 2d, entity -> entity.getType().getNameKey().equals("none")));
        assertNotNull(index.nearest(0d, 0d, 2d, entity -> entity.getType().getNameKey().equals("b")));
        b.setLocation(new OcEnginePreciseLocation(dimension, 50d, 0d));
        index.update(b);
        assertEquals(1, index.inRadius(0.5d, 0.5d, 1.5d).size());
        index.remove(a);
        assertEquals(2, index.getSize());
        assertEquals(0, index.inRadius(0d, 0d, 1d).size());
        index.clear();
        assertEquals(0, index.getSize());
        assertEquals(0, index.occupiedCellCount());
    }

    @Test
    @DisplayName("阵型规划：槽位数量匹配、就近分配、NONE 保留原偏移")
    void formationPlannerAssignsNearestSlots() {
        OcEngine engine = OcEngineTestSupport.engine(2L);
        OcEngineFormationPlanner planner = new OcEngineFormationPlanner();
        OcEngineEntityInstance close = OcEngineInstances.instantiate(engine,
                OcEngineTestSupport.entity("close"));
        close.setLocation(new OcEnginePreciseLocation(
                OcEngineTestSupport.dimension(engine), 0d, 0d));
        OcEngineEntityInstance distant = OcEngineInstances.instantiate(engine,
                OcEngineTestSupport.entity("distant"));
        distant.setLocation(new OcEnginePreciseLocation(
                OcEngineTestSupport.dimension(engine), 10d, 10d));
        OcEngineFormationPlan line = planner.plan(List.of(distant, close), 0d, 0d,
                OcEngineFormationShape.LINE, 1d);
        assertEquals(2, line.offsets().size());
        assertEquals(2, line.units().size());
        assertEquals(0, line.slotOfUnit().get(close.getId()),
                "the closest unit takes slot 0 at the anchor");
        assertEquals(1, line.slotOfUnit().get(distant.getId()));

        OcEngineFormationPlan none = planner.plan(List.of(close, distant), 1d, 1d,
                OcEngineFormationShape.NONE, 1d);
        assertEquals(-1d, none.offsets().get(0)[0], 1e-9,
                "NONE keeps the unit's current offset");
        assertEquals(9d, none.offsets().get(1)[1], 1e-9,
                "NONE keeps the unit's current offset relative to the anchor");

        OcEngineFormationPlan wedge = planner.plan(List.of(close, distant), 0d, 0d,
                OcEngineFormationShape.WEDGE, 1d);
        assertEquals(2, wedge.offsets().size());
        assertEquals(0.75d, planner.defaultSpacing(List.of(close)), 1e-9,
                "the widest body (0.3) times two times the scale beats the floor");
        assertEquals(OcEngineFormationPlanner.DEFAULT_SPACING_SCALE, planner.spacingScale());
    }

    @Test
    @DisplayName("管线骨架：显式列表序即执行序，describe 输出系统名表")
    void pipelineRunsInExplicitListOrder() {
        OcEngine engine = OcEngineTestSupport.engine(3L);
        List<OcEngineSimulationSystem> systems = engine.getPipeline().getSystems();
        List<String> expectedNames = List.of("chunk-loading", "tasks", "movement", "combat",
                "order-progress", "logistic", "portal", "regeneration", "instructions");
        assertEquals(expectedNames.size(), systems.size(), "one system per assembled slot");
        for (int i = 0; i < expectedNames.size(); i++) {
            assertEquals(expectedNames.get(i), systems.get(i).name(),
                    "the list order is the execution order");
        }
        assertEquals(expectedNames, engine.getPipeline().describe());
    }
}
