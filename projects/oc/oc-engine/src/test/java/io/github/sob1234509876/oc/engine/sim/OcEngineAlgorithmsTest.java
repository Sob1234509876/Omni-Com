package io.github.sob1234509876.oc.engine.sim;

import static org.junit.jupiter.api.Assertions.assertNull;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The ported algorithm library on its own: deterministic random, seeded value noise, the A* finder
 * with string pulling, the grid spatial index and the formation planner. One behaviour group per
 * @Test.
 */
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
            org.junit.jupiter.api.Assertions.fail("a zero bound must throw");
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
        assertEquals(a.tileFor(7, 9).getName(), b.tileFor(7, 9).getName());
        int differences = 0;
        for (int x = 0; x < 40; x++) {
            for (int y = 0; y < 40; y++) {
                if (!a.tileFor(x, y).getName().equals(c.tileFor(x, y).getName())) {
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
        io.github.sob1234509876.oc.engine.OcEngineDimension dimension =
                OcEngineTestSupport.dimension(engine);
        a.setLocation(new io.github.sob1234509876.oc.engine.OcEnginePreciseLocation(dimension, 0d, 0d));
        b.setLocation(new io.github.sob1234509876.oc.engine.OcEnginePreciseLocation(dimension, 1d, 0d));
        far.setLocation(new io.github.sob1234509876.oc.engine.OcEnginePreciseLocation(dimension, 100d, 100d));
        index.insert(a);
        index.insert(b);
        index.insert(far);
        assertEquals(3, index.getSize());
        assertEquals(2, index.inRadius(0.5d, 0.5d, 1.5d).size());
        assertNull(index.nearest(0d, 0d, 2d, entity -> entity.getType().getName().equals("none")));
        assertNotNull(index.nearest(0d, 0d, 2d, entity -> entity.getType().getName().equals("b")));
        b.setLocation(new io.github.sob1234509876.oc.engine.OcEnginePreciseLocation(dimension, 50d, 0d));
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
    @DisplayName("阵型规划：槽位数量匹配、就近分配、 NONE 保留原偏移")
    void formationPlannerAssignsNearestSlots() {
        OcEngine engine = OcEngineTestSupport.engine(2L);
        OcEngineFormationPlanner planner = new OcEngineFormationPlanner();
        OcEngineEntityInstance close = OcEngineInstances.instantiate(engine,
                OcEngineTestSupport.entity("close"));
        close.setLocation(new io.github.sob1234509876.oc.engine.OcEnginePreciseLocation(
                OcEngineTestSupport.dimension(engine), 0d, 0d));
        OcEngineEntityInstance distant = OcEngineInstances.instantiate(engine,
                OcEngineTestSupport.entity("distant"));
        distant.setLocation(new io.github.sob1234509876.oc.engine.OcEnginePreciseLocation(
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
