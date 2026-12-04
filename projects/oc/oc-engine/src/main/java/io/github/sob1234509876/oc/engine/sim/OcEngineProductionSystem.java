package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemStack;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineInventoryAccess;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildOrder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineProductionOrder;
import io.github.sob1234509876.oc.engine.task.OcEngineBuildTask;
import io.github.sob1234509876.oc.engine.task.OcEngineProduceTask;
import io.github.sob1234509876.oc.googology.Natural;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Phase 500: advances the production and construction queues. Ported from the old
 * {@code oc-rts-engine} {@code ProductionSystem}, retargeted to the factory/builder instance model.
 * The central rules:
 *
 * <ul>
 *   <li>a factory never owns materials: the order's input inventory must cover the recipe inputs
 *       before the order starts, and the system only advances the head order of each queue, one
 *       batch step per tick;</li>
 *   <li>progress advances by {@code batchSize * speedMultiplier} batches per tick, capped by what
 *       the inputs still cover and by the remaining order amount;</li>
 *   <li>every completed batch pushes the recipe outputs into the order's output inventory;</li>
 *   <li>a builder consumes its build recipe inputs once, then accumulates
 *       {@link OcEngineBuildOrder#BUILD_WORK} work at the builder's speed and places the finished
 *       building into the owner's chunk.</li>
 * </ul>
 */
public final class OcEngineProductionSystem implements OcEngineSimulationSystem {

    @NonNull
    private final List<OcEngineProduceTask> produceQueue = new ArrayList<>();

    @NonNull
    private final List<OcEngineBuildTask> buildQueue = new ArrayList<>();

    /** Queues a produce task; converted to a factory order in the production phase. */
    public void submitProduce(@NonNull OcEngineProduceTask task) {
        produceQueue.add(task);
    }

    /** Queues a build task; converted to a builder order in the production phase. */
    public void submitBuild(@NonNull OcEngineBuildTask task) {
        buildQueue.add(task);
    }

    @Override
    public @NonNull String name() {
        return "production";
    }

    @Override
    public int order() {
        return 500;
    }

    @Override
    public void tick(@NonNull OcEngine engine) {
        convertQueues(engine);
        for (OcEngineDimension dimension : engine.dimensions()) {
            for (OcEngineChunk chunk : chunksOf(dimension)) {
                for (OcEngineBuildingInstance building : OcEngineChunkAccess.buildingsIn(chunk)) {
                    runProducers(building.getFactories());
                    runBuilders(engine, building.getBuilders(), building);
                }
                for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    runProducers(entity.getFactories());
                    runBuilders(engine, entity.getBuilders(), entity);
                }
            }
        }
    }

    /** Converts this tick's submitted tasks into orders on the component queues. */
    private void convertQueues(@NonNull OcEngine engine) {
        for (OcEngineProduceTask task : produceQueue) {
            OcEngineInstances.offerProduction(task.getFactoryInstance(), task.getRecipe(),
                    task.getAmount());
        }
        produceQueue.clear();
        for (OcEngineBuildTask task : buildQueue) {
            OcEngineInstances.offerBuild(engine, task.getBuilderInstance(), task.getRecipe(),
                    task.getX(), task.getY());
        }
        buildQueue.clear();
    }

    private void runProducers(@NonNull Iterable<io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactoryInstance> factories) {
        for (io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactoryInstance factory : factories) {
            tickFactory(factory);
        }
    }

    private void runBuilders(@NonNull OcEngine engine,
            @NonNull Iterable<io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilderInstance> builders,
            @NonNull Object owner) {
        for (io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilderInstance builder : builders) {
            tickBuilder(engine, builder, owner);
        }
    }

    /** One production step on the head order; input gated, batch sized, output pushed. */
    private void tickFactory(@NonNull io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiFactoryInstance factory) {
        var head = factory.getOrders().peek();
        if (!(head instanceof OcEngineProductionOrder order)) {
            return;
        }
        OcEngineInventoryInstance input = order.getInput();
        OcEngineInventoryInstance output = order.getOutput();
        // Capacity this tick: batchSize * speedMultiplier, at least one batch for degenerate types.
        Natural capacity = OcEngineAmounts.natural(factory.getType().getBatchSize())
                .multiply(OcEngineAmounts.natural(factory.getType().getSpeedMultiplier()));
        if (capacity.isZero()) {
            capacity = Natural.ONE;
        }
        Natural remaining = OcEngineAmounts.subtractClamped(order.getAmount(), order.getProgress());
        Natural affordable = batchesAffordable(input, order.getRecipe().getInput());
        Natural batches = capacity.min(remaining).min(affordable);
        if (batches.isZero()) {
            return;
        }
        // Inputs are consumed per executed batch, capped by what the inventory can pay for.
        consumeInputs(input, order.getRecipe().getInput(), batches);
        for (var stack : order.getRecipe().getOutput()) {
            OcEngineItemStack outputStack = (OcEngineItemStack) stack;
            OcEngineInventoryAccess.put(output, outputStack.getType(),
                    OcEngineAmounts.natural(outputStack.getAmount()).multiply(batches));
        }
        // (input stacks are API typed; the engine's own content is OcEngineItemStack instances)
        order.setProgress(OcEngineAmounts.add(order.getProgress(), batches));
        if (OcEngineAmounts.atLeast(order.getProgress(), order.getAmount())) {
            factory.getOrders().poll();
        }
    }

    /** One construction step on the head build order; input gated, speed scaled, building placed. */
    private void tickBuilder(@NonNull OcEngine engine,
            @NonNull io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuilderInstance builder,
            @NonNull Object owner) {
        var head = builder.getOrders().peek();
        if (!(head instanceof OcEngineBuildOrder order)) {
            return;
        }
        OcEngineInventoryInstance input = order.getInput();
        if (!order.isStarted()) {
            if (!coversInputs(input, order.getRecipe().getInput(), Natural.ONE)) {
                return;
            }
            consumeInputs(input, order.getRecipe().getInput(), Natural.ONE);
            order.setStarted(true);
        }
        order.setProgress(OcEngineAmounts.add(order.getProgress(), builder.getType().getSpeed()));
        if (order.getProgress().toLongSaturated() < OcEngineBuildOrder.BUILD_WORK) {
            return;
        }
        OcEngineBuildingInstance building = OcEngineInstances.instantiate(engine,
                order.getRecipe().getOutput());
        OcEngineChunk chunk = chunkOf(owner);
        if (chunk != null) {
            // The build flow stands the building on its anchor tile: location first, then the
            // chunk write that puts the instance onto the tile grid.
            OcEngineDimension dimension = OcEngineChunkAccess.dimensionOf(engine, chunk);
            building.setLocation(new io.github.sob1234509876.oc.engine.OcEngineLocation(dimension,
                    order.getLocation().getX(), order.getLocation().getY()));
            chunk.placeBuilding(building);
        }
        builder.getOrders().poll();
    }

    /** Whether the inventory covers the listed input stacks {@code batches} times over. */
    private boolean coversInputs(@NonNull OcEngineInventoryInstance inventory,
            @NonNull Iterable<OcEngineApiItemStack> inputs,
            @NonNull Natural batches) {
        for (var stack : inputs) {
            Natural needed = OcEngineAmounts.natural(stack.getAmount()).multiply(batches);
            if (!OcEngineInventoryAccess.hasAtLeast(inventory, stack.getType().getName(), needed)) {
                return false;
            }
        }
        return true;
    }

    private void consumeInputs(@NonNull OcEngineInventoryInstance inventory,
            @NonNull Iterable<OcEngineApiItemStack> inputs,
            @NonNull Natural batches) {
        for (var stack : inputs) {
            Natural needed = OcEngineAmounts.natural(stack.getAmount()).multiply(batches);
            OcEngineInventoryAccess.take(inventory, stack.getType().getName(), needed);
        }
    }

    /** How many whole batches the inventory can still pay for, saturating when an input is free. */
    @NonNull
    private Natural batchesAffordable(@NonNull OcEngineInventoryInstance inventory,
            @NonNull Iterable<OcEngineApiItemStack> inputs) {
        Natural affordable = Natural.BEYOND;
        for (var stack : inputs) {
            Natural perBatch = OcEngineAmounts.natural(stack.getAmount());
            if (perBatch.isZero()) {
                continue;
            }
            Natural available = OcEngineInventoryAccess.amountOf(inventory, stack.getType().getName());
            affordable = affordable.min(available.divide(perBatch));
        }
        return affordable;
    }

    private OcEngineChunk chunkOf(@NonNull Object owner) {
        if (owner instanceof OcEngineEntityInstance entity) {
            return entity.getChunk();
        }
        if (owner instanceof OcEngineBuildingInstance building) {
            return building.getChunk();
        }
        return null;
    }

    @NonNull
    private List<OcEngineChunk> chunksOf(@NonNull OcEngineDimension dimension) {
        List<OcEngineChunk> chunks = new ArrayList<>();
        for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
            if (raw instanceof OcEngineChunk chunk) {
                chunks.add(chunk);
            }
        }
        return chunks;
    }
}
