package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.gt.EntityType;
import io.github.sob1234509876.oc.engine.api.instruction.OcEngineApiInstructionMode;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrier;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityTag;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemTag;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortal;
import io.github.sob1234509876.oc.engine.gt.logistic.OcEnginePipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineRecipe;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineAntiBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret;
import io.github.sob1234509876.oc.engine.instruction.OcEngineLogisticInstruction;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.engine.sim.OcEngineNoiseChunkGenerator;
import io.github.sob1234509876.oc.googology.Natural;
import lombok.NonNull;
import lombok.experimental.UtilityClass;

/**
 * Shared test content factory. Every creation time is the fixed {@code 0} so two engine runs built
 * from the same script produce byte identical snapshots; every number is small and explicit so a
 * failed assertion is readable.
 */
@UtilityClass
public class OcEngineTestSupport {

    @NonNull
    public OcEngine engine(long seed) {
        OcEngine engine = new OcEngine(seed);
        engine.init();
        return engine;
    }

    @NonNull
    public OcEngineDimension dimension(@NonNull OcEngine engine) {
        return engine.dimensions().get(0);
    }

    @NonNull
    public OcEngineDimension secondDimension(@NonNull OcEngine engine) {
        OcEngineDimension moon = new OcEngineDimension("moon", "The second dimension of a test.",
                0L, weather(), new OcEngineNoiseChunkGenerator(7L));
        engine.getMaps().iterator().next().getDimensions().add(moon);
        return moon;
    }

    @NonNull
    public OcEngineWeather weather() {
        return new OcEngineWeather("clear", "test weather", 0L, OcEngineTextures.DEFAULT_TEXTURE);
    }

    @NonNull
    public OcEngineItemTag itemTag(@NonNull String name) {
        return new OcEngineItemTag(name, "tag " + name, 0L, OcEngineTextures.DEFAULT_TEXTURE);
    }

    @NonNull
    public OcEngineEntityTag entityTag(@NonNull String name) {
        return new OcEngineEntityTag(name, "tag " + name, 0L, OcEngineTextures.DEFAULT_TEXTURE);
    }

    @NonNull
    public OcEngineItem item(@NonNull String name, @NonNull OcEngineItemTag... tags) {
        OcEngineItem item = new OcEngineItem(name, "item " + name, 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
        for (OcEngineItemTag tag : tags) {
            item.getTags().add(tag);
        }
        return item;
    }

    @NonNull
    public OcEngineItemStack stack(@NonNull OcEngineItem item, long amount) {
        return OcEngineItemStack.of(item, Natural.of(amount));
    }

    @NonNull
    public OcEngineInventory inventory(@NonNull String name, boolean inputBus, boolean outputBus,
            long size) {
        OcEngineInventory inventory = new OcEngineInventory(name, "inventory " + name, 0L);
        inventory.setInputBus(inputBus);
        inventory.setOutputBus(outputBus);
        inventory.setSize(size == -1 ? Natural.BEYOND : Natural.of(size));
        return inventory;
    }

    @NonNull
    public OcEngineEntity entity(@NonNull String name) {
        OcEngineEntity entity = new OcEngineEntity(name, "entity " + name, 0L);
        entity.setEntityType(EntityType.PASSIVE);
        entity.setMaxSpeed(1.0d);
        entity.setRadius(0.3d);
        entity.setMaxHealth(Natural.of(10L));
        entity.setMaxShield(Natural.of(0L));
        // Every test entity carries one general purpose inventory so the logistic and production
        // tests can resolve a bus without per test wiring.
        entity.getInventories().add(inventory(name + "-bag", true, true, 1000L));
        return entity;
    }

    @NonNull
    public OcEngineBuilding building(@NonNull String name, int width, int height) {
        OcEngineBuilding building = new OcEngineBuilding(name, "building " + name, 0L);
        building.setWidth(width);
        building.setHeight(height);
        building.setMaxHealth(Natural.of(50L));
        return building;
    }

    @NonNull
    public OcEngineCarrier carrier(long maxSize) {
        OcEngineCarrier carrier = new OcEngineCarrier("carrier", "test carrier", 0L);
        carrier.setMaxSize(Natural.of(maxSize));
        return carrier;
    }

    @NonNull
    public OcEnginePortal portal(long maxFlow, int rate) {
        OcEnginePortal portal = new OcEnginePortal("portal", "test portal", 0L);
        portal.setMaxFlow(Natural.of(maxFlow));
        portal.setRate(rate);
        return portal;
    }

    @NonNull
    public OcEnginePipe pipe(long maxFlow, long regen) {
        OcEnginePipe pipe = new OcEnginePipe("pipe", "test pipe", 0L);
        pipe.setMaxFlow(Natural.of(maxFlow));
        pipe.setFlowRegenerationRate(Natural.of(regen));
        return pipe;
    }

    @NonNull
    public OcEngineBullet bullet(long damage, long lifespan, double speed, long powerNeeded) {
        OcEngineBullet bullet = new OcEngineBullet("shell", "test bullet", 0L);
        bullet.setDamage(Natural.of(damage));
        bullet.setLifespan(lifespan);
        bullet.setSpeed(speed);
        bullet.setPowerNeededToDestroy(Natural.of(powerNeeded));
        return bullet;
    }

    @NonNull
    public OcEngineTurret turret(@NonNull OcEngineBullet bullet, int ticksPerAttack) {
        OcEngineTurret turret = new OcEngineTurret("turret", "test turret", 0L, bullet);
        turret.setTicksPerAttack(ticksPerAttack);
        return turret;
    }

    @NonNull
    public OcEngineAntiBullet antiBullet(double range, long maxPower) {
        OcEngineAntiBullet antiBullet = new OcEngineAntiBullet("battery", "test battery", 0L);
        antiBullet.setRange(range);
        antiBullet.setMaxPower(Natural.of(maxPower));
        return antiBullet;
    }

    @NonNull
    public OcEngineFactory factory(long batchSize, long speedMultiplier) {
        OcEngineFactory factory = new OcEngineFactory("assembler", "test factory", 0L);
        factory.setBatchSize(Natural.of(batchSize));
        factory.setSpeedMultiplier(Natural.of(speedMultiplier));
        return factory;
    }

    @NonNull
    public OcEngineBuilder builder(long speed) {
        OcEngineBuilder builder = new OcEngineBuilder("builder", "test builder", 0L);
        builder.setSpeed(Natural.of(speed));
        return builder;
    }

    @NonNull
    public OcEngineRecipe recipe(@NonNull String name,
            @NonNull Iterable<OcEngineItemStack> input, @NonNull Iterable<OcEngineItemStack> output) {
        OcEngineRecipe recipe = new OcEngineRecipe(name, "recipe " + name, 0L);
        for (OcEngineItemStack stack : input) {
            recipe.getInput().add(stack);
        }
        for (OcEngineItemStack stack : output) {
            recipe.getOutput().add(stack);
        }
        return recipe;
    }

    @NonNull
    public OcEngineBuildRecipe buildRecipe(@NonNull String name,
            @NonNull Iterable<OcEngineItemStack> input, @NonNull OcEngineBuilding output) {
        OcEngineBuildRecipe recipe = new OcEngineBuildRecipe(name, "build " + name, 0L, output);
        for (OcEngineItemStack stack : input) {
            recipe.getInput().add(stack);
        }
        return recipe;
    }

    /** A training recipe: item stacks per batch in, the entity type materialised out. */
    @NonNull
    public OcEngineEntityRecipe entityRecipe(@NonNull String name,
            @NonNull Iterable<OcEngineItemStack> input, @NonNull OcEngineEntity unit) {
        OcEngineEntityRecipe recipe = new OcEngineEntityRecipe(name, "train " + name, 0L, unit);
        for (OcEngineItemStack stack : input) {
            recipe.getInput().add(stack);
        }
        return recipe;
    }

    /**
     * An entity with an assembly component: one input bus bag and one dedicated output bus bag, so
     * production orders have distinct input and output inventories.
     */
    @NonNull
    public OcEngineEntityInstance assembler(@NonNull OcEngine engine, long batchSize,
            long speedMultiplier, long tileX, long tileY) {
        OcEngineEntity type = entity("assembler");
        ((OcEngineInventory) type.getInventories().get(0)).setOutputBus(false);
        type.getFactories().add(factory(batchSize, speedMultiplier));
        OcEngineEntityInstance instance = OcEngineInstances.spawn(engine, type,
                dimension(engine), tileX, tileY);
        instance.getInventories().add(OcEngineInstances.instantiate(engine,
                inventory("out", false, true, 1000L)));
        return instance;
    }

    /** An entity with one builder component and the default inventory bag. */
    @NonNull
    public OcEngineEntityInstance builder(@NonNull OcEngine engine, long speed,
            long tileX, long tileY) {
        OcEngineEntity type = entity("builder");
        type.getBuilders().add(builder(speed));
        OcEngineEntityInstance instance = OcEngineInstances.spawn(engine, type,
                dimension(engine), tileX, tileY);
        ((io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance) instance.getBuilders().get(0)).setOwner(instance);
        return instance;
    }

    @NonNull
    public OcEngineLogisticInstruction keepStocked(@NonNull String name,
            @NonNull OcEngineInventoryInstance source, @NonNull OcEngineInventoryInstance target,
            long amount) {
        return keepStocked(name, source, target, amount, 0, 0L);
    }

    /** Full lifecycle control: {@code loops} (0 = infinite) and {@code intervalTicks} (0 = none). */
    @NonNull
    public OcEngineLogisticInstruction keepStocked(@NonNull String name,
            @NonNull OcEngineInventoryInstance source, @NonNull OcEngineInventoryInstance target,
            long amount, int loops, long intervalTicks) {
        return new OcEngineLogisticInstruction(name, source, target, Natural.of(amount),
                OcEngineApiInstructionMode.KEEP_STOCKED, loops, intervalTicks);
    }

    @NonNull
    public OcEngineLogisticInstruction transfer(@NonNull String name,
            @NonNull OcEngineInventoryInstance source, @NonNull OcEngineInventoryInstance target,
            long amount) {
        return transfer(name, source, target, amount, 0, 0L);
    }

    /** Full lifecycle control: {@code loops} (0 = infinite) and {@code intervalTicks} (0 = none). */
    @NonNull
    public OcEngineLogisticInstruction transfer(@NonNull String name,
            @NonNull OcEngineInventoryInstance source, @NonNull OcEngineInventoryInstance target,
            long amount, int loops, long intervalTicks) {
        return new OcEngineLogisticInstruction(name, source, target, Natural.of(amount),
                OcEngineApiInstructionMode.TRANSFER, loops, intervalTicks);
    }

    /** Total number of flying bullets over all loaded chunks. */
    public int bulletCount(@NonNull OcEngine engine) {
        int total = 0;
        for (OcEngineDimension dimension : engine.dimensions()) {
            for (io.github.sob1234509876.oc.engine.api.OcEngineApiChunk raw : dimension.getLoadedChunks()) {
                if (raw instanceof OcEngineChunk chunk) {
                    total += OcEngineChunkAccess.bulletsIn(chunk).size();
                }
            }
        }
        return total;
    }
}
