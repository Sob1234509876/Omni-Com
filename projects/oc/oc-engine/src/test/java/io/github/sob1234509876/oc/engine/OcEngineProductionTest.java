package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import static org.junit.jupiter.api.Assertions.assertFalse;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildOrder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineProductionOrder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineRecipe;
import io.github.sob1234509876.oc.googology.Natural;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Production and construction as order queue concerns: orders offered on the factory/builder queues
 * advance by batchSize * speedMultiplier (production) or builder speed (build), input gated, with
 * the queue progress reading in work units. One behaviour group per @Test.
 */
class OcEngineProductionTest {

    @Test
    @DisplayName("produce 订单端到端：3 批订单逐 tick 推进，产物进入 output 库存")
    void produceOrderFillsTheOutputInventory() {
        OcEngine engine = OcEngineTestSupport.engine(1L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        var ore = OcEngineTestSupport.item("ore");
        var ingot = OcEngineTestSupport.item("ingot");
        OcEngineEntityInstance worker = OcEngineTestSupport.assembler(engine, 1L, 1L, 5L, 5L);
        OcEngineInventoryInstance input = (OcEngineInventoryInstance) worker.getInventories().get(0);
        OcEngineInventoryInstance output = (OcEngineInventoryInstance) worker.getInventories().get(1);
        OcEngineInventoryAccess.put(input, ore, Natural.of(6L));
        OcEngineRecipe recipe = OcEngineTestSupport.recipe("smelt",
                java.util.List.of(OcEngineTestSupport.stack(ore, 2L)),
                java.util.List.of(OcEngineTestSupport.stack(ingot, 1L)));
        OcEngineInstances.offerProduction(
                (io.github.sob1234509876.oc.engine.gt.production.OcEngineFactoryInstance)
                        worker.getFactories().get(0), recipe, Natural.of(3L));

        for (int i = 0; i < 3; i++) {
            engine.tick();
        }
        assertEquals(0, input.getItems().size(), "all six ore consumed, two per batch");
        assertEquals(Natural.ZERO, input.getUsedSpace());
        assertEquals(1, output.getItems().size());
        OcEngineItemStack produced = (OcEngineItemStack) output.getItems().get(0);
        assertSame(ingot, produced.getType());
        assertEquals(Natural.of(3L), produced.getAmount(), "one ingot per batch");
        assertEquals(Natural.of(3L), output.getUsedSpace());
        assertTrue(worker.getFactories().get(0).getOrderQueue().getCurrent().get().isEmpty(),
                "the order is done");
    }

    @Test
    @DisplayName("产能 = batchSize * speedMultiplier：一次 tick 推进四批，队列进度可读")
    void capacityIsBatchSizeTimesSpeedMultiplier() {
        OcEngine engine = OcEngineTestSupport.engine(2L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        var ore = OcEngineTestSupport.item("ore");
        var ingot = OcEngineTestSupport.item("ingot");
        OcEngineEntityInstance worker = OcEngineTestSupport.assembler(engine, 2L, 2L, 5L, 5L);
        OcEngineInventoryInstance input = (OcEngineInventoryInstance) worker.getInventories().get(0);
        OcEngineInventoryInstance output = (OcEngineInventoryInstance) worker.getInventories().get(1);
        OcEngineInventoryAccess.put(input, ore, Natural.of(5L));
        OcEngineRecipe recipe = OcEngineTestSupport.recipe("fast-smelt",
                java.util.List.of(OcEngineTestSupport.stack(ore, 1L)),
                java.util.List.of(OcEngineTestSupport.stack(ingot, 1L)));
        var queue = worker.getFactories().get(0).getOrderQueue();
        OcEngineInstances.offerProduction(
                (io.github.sob1234509876.oc.engine.gt.production.OcEngineFactoryInstance)
                        worker.getFactories().get(0), recipe, Natural.of(5L));

        engine.tick();
        assertEquals(4L, queue.getProgress().get().orElseThrow().toLongSaturated(),
                "capacity 2x2 advanced four batches in the first tick");
        engine.tick();
        assertTrue(queue.getCurrent().get().isEmpty(), "5 batches in 2 ticks");
        assertEquals(Natural.of(5L), OcEngineInventoryAccess.amountOf(output, "ingot"));
    }

    @Test
    @DisplayName("输入不足时订单停在不完整批次上，补料后继续推进")
    void missingInputsHoldTheOrderBack() {
        OcEngine engine = OcEngineTestSupport.engine(3L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        var ore = OcEngineTestSupport.item("ore");
        var ingot = OcEngineTestSupport.item("ingot");
        OcEngineEntityInstance worker = OcEngineTestSupport.assembler(engine, 1L, 1L, 5L, 5L);
        OcEngineInventoryInstance input = (OcEngineInventoryInstance) worker.getInventories().get(0);
        OcEngineInventoryInstance output = (OcEngineInventoryInstance) worker.getInventories().get(1);
        OcEngineInventoryAccess.put(input, ore, Natural.of(3L));
        OcEngineRecipe recipe = OcEngineTestSupport.recipe("short-smelt",
                java.util.List.of(OcEngineTestSupport.stack(ore, 2L)),
                java.util.List.of(OcEngineTestSupport.stack(ingot, 1L)));
        var queue = worker.getFactories().get(0).getOrderQueue();
        OcEngineInstances.offerProduction(
                (io.github.sob1234509876.oc.engine.gt.production.OcEngineFactoryInstance)
                        worker.getFactories().get(0), recipe, Natural.of(3L));

        engine.tick();
        engine.tick();
        OcEngineProductionOrder order = (OcEngineProductionOrder) queue.getCurrent().get()
                .orElse(null);
        assertNotNull(order);
        assertEquals(1L, queue.getProgress().get().orElseThrow().toLongSaturated(),
                "only one affordable batch ran");
        assertEquals(Natural.of(1L), OcEngineInventoryAccess.amountOf(output, "ingot"));

        OcEngineInventoryAccess.put(input, ore, Natural.of(5L));
        engine.tick();
        engine.tick();
        assertTrue(queue.getCurrent().get().isEmpty(), "order finished after top up");
        assertEquals(Natural.of(3L), OcEngineInventoryAccess.amountOf(output, "ingot"));
    }

    @Test
    @DisplayName("build 订单端到端：累计工时后建筑落到锚点 TileInstance 上")
    void buildOrderPlacesTheBuildingIntoTheChunk() {
        OcEngine engine = OcEngineTestSupport.engine(4L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        var plank = OcEngineTestSupport.item("plank");
        OcEngineEntityInstance builder = OcEngineTestSupport.builder(engine, 1L, 6L, 8L);
        OcEngineInventoryInstance bag = (OcEngineInventoryInstance) builder.getInventories().get(0);
        OcEngineInventoryAccess.put(bag, plank, Natural.of(6L));
        OcEngineBuilding hut = OcEngineTestSupport.building("hut", 2, 3);
        OcEngineBuildRecipe recipe = OcEngineTestSupport.buildRecipe("hut-recipe",
                java.util.List.of(OcEngineTestSupport.stack(plank, 5L)), hut);
        OcEngineInstances.offerBuild(engine,
                (io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance)
                        builder.getBuilders().get(0), recipe, 30L, 30L);

        for (int i = 0; i < 11; i++) {
            engine.tick();
        }
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        java.util.List<OcEngineBuildingInstance> buildings = OcEngineChunkAccess.buildingsIn(chunk);
        assertEquals(1, buildings.size(), "buildings live on the tile grid now");
        OcEngineBuildingInstance built = buildings.get(0);
        assertSame(hut, built.getType());
        assertEquals(30L, built.getLocation().getX());
        assertEquals(30L, built.getLocation().getY());
        assertEquals(Natural.of(50L), built.getHealth(), "the building starts at full health");
        assertSame(chunk, built.getChunk());
        assertSame(built, chunk.getTileInstance(30, 30).getBuilding().orElse(null),
                "the building stands on the anchor tile instance");
        assertEquals(1, bag.getItems().size(), "one partial plank stack remains");
        assertEquals(Natural.of(1L), bag.getItems().get(0).getAmount(), "six planks minus five");
        assertTrue(builder.getBuilders().get(0).getOrderQueue().getCurrent().get().isEmpty());
    }

    @Test
    @DisplayName("建材不足时建造订单等待，补料后继续")
    void buildWaitsForMaterials() {
        OcEngine engine = OcEngineTestSupport.engine(5L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        var plank = OcEngineTestSupport.item("plank");
        OcEngineEntityInstance builder = OcEngineTestSupport.builder(engine, 1L, 2L, 8L);
        OcEngineBuilding hut = OcEngineTestSupport.building("hut", 2, 3);
        OcEngineBuildRecipe recipe = OcEngineTestSupport.buildRecipe("hut-recipe",
                java.util.List.of(OcEngineTestSupport.stack(plank, 5L)), hut);
        OcEngineInstances.offerBuild(engine,
                (io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance)
                        builder.getBuilders().get(0), recipe, 12L, 12L);

        engine.tick();
        engine.tick();
        OcEngineBuildOrder order = (OcEngineBuildOrder) builder.getBuilders().get(0).getOrderQueue()
                .getCurrent().get().orElse(null);
        assertNotNull(order);
        assertFalse(order.isStarted(), "no inputs consumed while materials are missing");
        assertEquals(0, OcEngineChunkAccess.buildingsIn(dimension.loadChunk(0L, 0L)).size());

        OcEngineInventoryAccess.put(builder.getInventories().get(0),
                plank, Natural.of(5L));
        for (int i = 0; i < 11; i++) {
            engine.tick();
        }
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        assertEquals(1, OcEngineChunkAccess.buildingsIn(chunk).size());
        assertEquals(12L, OcEngineChunkAccess.buildingsIn(chunk).get(0).getLocation().getX());
    }

    @Test
    @DisplayName("EntityRecipe：构造形状镜像 Recipe（输入/输出单元），registry 可按名解析")
    void entityRecipeConstructsAndResolvesThroughTheRegistry() {
        OcEngine engine = OcEngineTestSupport.engine(6L);
        var ore = OcEngineTestSupport.item("ore");
        OcEngineEntity unit = OcEngineTestSupport.entity("trained");
        OcEngineEntityRecipe recipe = OcEngineTestSupport.entityRecipe("recruit",
                java.util.List.of(OcEngineTestSupport.stack(ore, 2L)), unit);
        assertEquals("recruit", recipe.getName());
        assertSame(unit, recipe.getUnit(), "the recipe materialises this unit type");
        assertEquals(1, recipe.getInput().size(), "two ore per batch");
        assertTrue(recipe.getRecipeUsers().isEmpty(), "no factory mounted the recipe yet");

        // The engine keeps an empty registry per content kind; content registers under the name
        // and command translation resolves by that name.
        var registry = engine.registryOf(
                io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiEntityRecipe.class);
        assertNotNull(registry, "the engine registered the entity recipe kind");
        registry.put(recipe.getName(), recipe);
        assertSame(recipe, registry.get("recruit"), "resolvable by name");
    }
}
