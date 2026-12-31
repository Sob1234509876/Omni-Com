package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrier;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrierInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortal;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import io.github.sob1234509876.oc.engine.gt.logistic.OcEnginePipe;
import io.github.sob1234509876.oc.engine.gt.logistic.OcEnginePipeInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildOrder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactoryInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineProductionOrder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineRecipe;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineAntiBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineAntiBulletInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBulletInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurretInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;
import lombok.experimental.UtilityClass;

// The type to instance factory. The API models content in pairs: the type (blueprint) carries the
// numbers, the instance is a deep copy of that blueprint with its own live state. Every
// instantiate here walks the type's component lists, instantiates each component and links the
// instance back to its type (getType()), with ids minted from the engine counter so they are
// unique per engine run.
@UtilityClass
public class OcEngineInstances {

    // Instantiates an entity type and spawns the instance at the tile centre of (tileX, tileY) in
    // the dimension, loading the chunk on demand.
    @NonNull
    public OcEngineEntityInstance spawn(@NonNull OcEngine engine,
            @NonNull OcEngineEntity type,
            @NonNull OcEngineDimension dimension, long tileX, long tileY) {
        OcEngineEntityInstance instance = instantiate(engine, type);
        OcEngineChunk chunk = dimension.loadChunk(chunkX(tileX), chunkY(tileY));
        instance.setLocation(new OcEnginePreciseLocation(dimension, tileX + 0.5d, tileY + 0.5d));
        instance.setChunk(chunk);
        chunk.getEntities().add(instance);
        return instance;
    }

    // Deep copies an entity type into a live instance: health and shield start full and every
    // component list (factories, carriers, inventories, portals, builders, turrets, anti bullets)
    // is instantiated from the type's component types.
    @NonNull
    public OcEngineEntityInstance instantiate(@NonNull OcEngine engine,
            @NonNull OcEngineEntity type) {
        OcEngineEntityInstance instance = new OcEngineEntityInstance(engine.nextInstanceId(), type,
                OcEngineAmounts.natural(type.getMaxHealth()),
                OcEngineAmounts.natural(type.getMaxShield()));
        for (var factory : type.getFactories()) {
            instance.getFactories().add(instantiate(engine, (OcEngineFactory) factory, instance));
        }
        for (var carrier : type.getCarriers()) {
            instance.getCarriers().add(instantiate(engine, (OcEngineCarrier) carrier, instance));
        }
        for (var inventory : type.getInventories()) {
            instance.getInventories().add(instantiate(engine, (OcEngineInventory) inventory));
        }
        for (var portal : type.getPortals()) {
            instance.getPortals().add(instantiate(engine, (OcEnginePortal) portal));
        }
        for (var builder : type.getBuilders()) {
            instance.getBuilders().add(instantiate(engine, (OcEngineBuilder) builder, instance));
        }
        for (var turret : type.getTurrets()) {
            instance.getTurrets().add(instantiate(engine, (OcEngineTurret) turret));
        }
        for (var antiBullet : type.getAntiBullet()) {
            instance.getAntiBullet().add(instantiate(engine, (OcEngineAntiBullet) antiBullet));
        }
        return instance;
    }

    // Deep copies a building type into a live instance; the instance inherits the type's camp
    // (the combat system judges the building's targets from it, so a type that never sets a team
    // stays neutral and never fires), and the caller places it in a chunk by setting the
    // coordinates and the chunk back-reference.
    @NonNull
    public OcEngineBuildingInstance instantiate(@NonNull OcEngine engine,
            @NonNull OcEngineBuilding type) {
        OcEngineBuildingInstance instance = new OcEngineBuildingInstance(engine.nextInstanceId(),
                type, OcEngineAmounts.natural(type.getMaxHealth()),
                OcEngineAmounts.natural(type.getMaxShield()));
        for (var factory : type.getFactories()) {
            instance.getFactories().add(instantiate(engine, (OcEngineFactory) factory, instance));
        }
        for (var portal : type.getPortals()) {
            instance.getPortals().add(instantiate(engine, (OcEnginePortal) portal));
        }
        for (var inventory : type.getInventories()) {
            instance.getInventories().add(instantiate(engine, (OcEngineInventory) inventory));
        }
        for (var carrier : type.getCarriers()) {
            instance.getCarriers().add(instantiate(engine, (OcEngineCarrier) carrier, instance));
        }
        for (var turret : type.getTurrets()) {
            instance.getTurrets().add(instantiate(engine, (OcEngineTurret) turret));
        }
        for (var builder : type.getBuilders()) {
            instance.getBuilders().add(instantiate(engine, (OcEngineBuilder) builder, instance));
        }
        for (var antiBullet : type.getAntiBullet()) {
            instance.getAntiBullet().add(instantiate(engine, (OcEngineAntiBullet) antiBullet));
        }
        instance.setTeam(type.getTeam());
        return instance;
    }

    // Instant placement: stands a finished building of the type at the anchor tile (tileX, tileY)
    // exactly the way a completed build does — a promoted (non-site) body, anchor location
    // stamped, footprint occupied through the chunk's placeBuilding — minus the build order that
    // pays materials and ticks work. No site phase, no occupancy gate, no ground check: the
    // caller owns the site rule. Engine/tick thread only, like every world write.
    @NonNull
    public OcEngineBuildingInstance placeBuilding(@NonNull OcEngine engine,
            @NonNull OcEngineBuilding type, @NonNull OcEngineDimension dimension,
            long tileX, long tileY) {
        OcEngineBuildingInstance instance = instantiate(engine, type);
        instance.setBuilding(false);
        instance.setLocation(new OcEngineLocation(dimension, tileX, tileY));
        dimension.loadChunk(chunkX(tileX), chunkY(tileY)).placeBuilding(instance);
        return instance;
    }

    @NonNull
    public OcEngineFactoryInstance instantiate(@NonNull OcEngine engine,
            @NonNull OcEngineFactory type) {
        return new OcEngineFactoryInstance(engine.nextInstanceId(), type);
    }

    @NonNull
    public OcEngineFactoryInstance instantiate(@NonNull OcEngine engine,
            @NonNull OcEngineFactory type,
            @NonNull Object owner) {
        OcEngineFactoryInstance instance = instantiate(engine, type);
        instance.setOwner(owner);
        return instance;
    }

    @NonNull
    public OcEngineBuilderInstance instantiate(@NonNull OcEngine engine,
            @NonNull OcEngineBuilder type) {
        return new OcEngineBuilderInstance(engine.nextInstanceId(), type);
    }

    @NonNull
    public OcEngineBuilderInstance instantiate(@NonNull OcEngine engine,
            @NonNull OcEngineBuilder type,
            @NonNull Object owner) {
        OcEngineBuilderInstance instance = instantiate(engine, type);
        instance.setOwner(owner);
        return instance;
    }

    @NonNull
    public OcEngineCarrierInstance instantiate(@NonNull OcEngine engine,
            @NonNull OcEngineCarrier type) {
        return new OcEngineCarrierInstance(engine.nextInstanceId(), type);
    }

    @NonNull
    public OcEngineCarrierInstance instantiate(@NonNull OcEngine engine,
            @NonNull OcEngineCarrier type, @NonNull Object owner) {
        OcEngineCarrierInstance instance = instantiate(engine, type);
        instance.setOwner(owner);
        return instance;
    }

    @NonNull
    public OcEngineInventoryInstance instantiate(@NonNull OcEngine engine,
            @NonNull OcEngineInventory type) {
        return new OcEngineInventoryInstance(engine.nextInstanceId(), type);
    }

    @NonNull
    public OcEnginePortalInstance instantiate(@NonNull OcEngine engine,
            @NonNull OcEnginePortal type) {
        return new OcEnginePortalInstance(engine.nextInstanceId(), type);
    }

    // The portal footprint: a portal stands on a 2x2 patch of connected buildable ground, so
    // the site rule's "several connected tiles" is the rectangle itself.
    public static final int PORTAL_FOOTPRINT = 2;

    // The portal site rule every portal placement must satisfy (this factory owns placement
    // rules alongside instance creation): the PORTAL_FOOTPRINT patch at (tileX, tileY) must be
    // entirely passable buildable ground -- on hell that refuses the lava recolor of water, on
    // the surface water and rock -- so a portal can never spawn on lava. A rectangular
    // footprint is connected by construction, which covers the rule's connected-tiles half; the
    // per-tile passability check is what actually rejects lava/water/rock sites. Throws
    // IllegalStateException naming the offending tile. The queried chunks load on demand (the
    // tile read goes through the dimension), so callers may probe unloaded sites.
    public void requirePortalSite(@NonNull OcEngine engine,
            @NonNull OcEngineDimension dimension, long tileX, long tileY) {
        var passability = engine.passability(dimension);
        for (var dy = 0; dy < PORTAL_FOOTPRINT; dy++) {
            for (var dx = 0; dx < PORTAL_FOOTPRINT; dx++) {
                var x = tileX + dx;
                var y = tileY + dy;
                if (!passability.passable((int) x, (int) y)) {
                    throw new IllegalStateException("Portal site tile (" + x + "," + y
                            + ") is not buildable ground");
                }
            }
        }
    }

    // Spawns a portal instance anchored at (tileX, tileY) -- the footprint's top-left tile --
    // after the site rule passed, and registers it on the dimension's placed portal list (the
    // one enumeration snapshot, frame path and command resolution share). Every future portal
    // placement path must go through this method: skipping it bypasses the site rule and would
    // let a portal stand on lava.
    @NonNull
    public OcEnginePortalInstance spawnPortal(@NonNull OcEngine engine,
            @NonNull OcEngineDimension dimension, @NonNull OcEnginePortal type,
            long tileX, long tileY) {
        requirePortalSite(engine, dimension, tileX, tileY);
        var instance = instantiate(engine, type);
        instance.setLocation(new OcEngineLocation(dimension, tileX, tileY));
        dimension.getPortals().add(instance);
        return instance;
    }

    // Stands a gate back up where a persisted document says it stood. The one placement path
    // that skips the site rule on purpose: a standing gate is the record (like a restored
    // building, which also lands without a ground check), and the tiles it stands on were
    // buildable when the player raised it — a regenerated or re-archived chunk disagreeing must
    // not silently eat the player's gate. Every other placement goes through spawnPortal.
    @NonNull
    public OcEnginePortalInstance restorePortal(@NonNull OcEngine engine,
            @NonNull OcEngineDimension dimension, @NonNull OcEnginePortal type,
            long tileX, long tileY) {
        var instance = instantiate(engine, type);
        instance.setLocation(new OcEngineLocation(dimension, tileX, tileY));
        dimension.getPortals().add(instance);
        return instance;
    }

    // Lifts a placed gate off the world (the demolition path). A mounted portal component is
    // not a placed gate and is ignored. Returns whether a gate left its dimension.
    public boolean removePortal(@NonNull OcEngine engine, @NonNull OcEnginePortalInstance portal) {
        for (var dimension : engine.dimensions()) {
            if (dimension.getPortals().remove(portal)) {
                return true;
            }
        }
        return false;
    }

    // Whether the instance stands on some dimension's placed portal list.
    public boolean isPlaced(@NonNull OcEngine engine, @NonNull OcEnginePortalInstance portal) {
        for (var dimension : engine.dimensions()) {
            if (dimension.getPortals().contains(portal)) {
                return true;
            }
        }
        return false;
    }

    @NonNull
    public OcEngineTurretInstance instantiate(@NonNull OcEngine engine,
            @NonNull OcEngineTurret type) {
        return new OcEngineTurretInstance(engine.nextInstanceId(), type);
    }

    @NonNull
    public OcEngineBulletInstance instantiate(@NonNull OcEngine engine,
            @NonNull OcEngineBullet type) {
        return new OcEngineBulletInstance(engine.nextInstanceId(), type);
    }

    @NonNull
    public OcEngineAntiBulletInstance instantiate(@NonNull OcEngine engine,
            @NonNull OcEngineAntiBullet type) {
        return new OcEngineAntiBulletInstance(engine.nextInstanceId(), type);
    }

    // Instantiates a pipe type with its output side; the API getter for the output inventory is
    // non-null, so the caller has to supply the inventory instance the pipe pushes into.
    @NonNull
    public OcEnginePipeInstance instantiate(@NonNull OcEngine engine,
            @NonNull OcEnginePipe type,
            @NonNull OcEngineInventoryInstance output) {
        return new OcEnginePipeInstance(engine.nextInstanceId(), type, output);
    }

    // Copies one stack's item into a fresh live stack of the given amount; used by tasks and the
    // instruction system so the source stack object is never shared between inventories.
    @NonNull
    public OcEngineItemStack stackOf(@NonNull OcEngineItem item,
            @NonNull OcGggIntegerNumber amount) {
        return OcEngineItemStack.of(item, amount);
    }

    // Convenience for the server and tests: builds a production order for the factory with the
    // owner's first input bus (or first inventory) as input and the first output bus (or first
    // inventory) as output, then offers it on the factory's order queue. Issued under the "engine"
    // issuer marker (the engine system placed it); the total work is the batch amount. Returns the
    // order, or null when the factory owner has no inventory at all.
    public OcEngineProductionOrder offerProduction(@NonNull OcEngineFactoryInstance factory,
            @NonNull OcEngineRecipe recipe,
            @NonNull OcGggIntegerNumber amount) {
        OcEngineInventoryInstance input = busOf(factory, true);
        OcEngineInventoryInstance output = busOf(factory, false);
        if (input == null || output == null) {
            return null;
        }
        OcEngineProductionOrder order = new OcEngineProductionOrder("engine", recipe, amount,
                output, input);
        factory.getOrderQueue().offer(order);
        return order;
    }

    // Convenience for the server and tests: builds a build order for the builder with the owner's
    // inventories (same rule as production), anchored at the tile location in the owner's
    // dimension (or the engine's first dimension when the owner is not in the world yet), and
    // offers it on the builder's order queue. Issued under the "engine" issuer marker; the total
    // work is OcEngineBuildOrder#BUILD_WORK. Returns the order, or null when the builder owner
    // has no inventory.
    public OcEngineBuildOrder offerBuild(@NonNull OcEngine engine,
            @NonNull OcEngineBuilderInstance builder,
            @NonNull OcEngineBuildRecipe recipe, long tileX, long tileY) {
        OcEngineInventoryInstance input = busOf(builder, true);
        OcEngineInventoryInstance output = busOf(builder, false);
        if (input == null || output == null) {
            return null;
        }
        OcEngineDimension dimension = dimensionOfOwner(engine, builder);
        OcEngineBuildOrder order = new OcEngineBuildOrder("engine", recipe,
                new OcEngineLocation(dimension, tileX, tileY), output, input);
        builder.getOrderQueue().offer(order);
        return order;
    }

    // The owner's dimension (through its chunk), or the engine's first dimension as fallback.
    @NonNull
    private OcEngineDimension dimensionOfOwner(@NonNull OcEngine engine,
            @NonNull OcEngineBuilderInstance builder) {
        Object owner = builder.getOwner();
        OcEngineChunk chunk = null;
        if (owner instanceof OcEngineEntityInstance entity) {
            chunk = entity.getChunk();
        } else if (owner instanceof OcEngineBuildingInstance building) {
            chunk = building.getChunk();
        }
        return chunk != null
                ? OcEngineChunkAccess.dimensionOf(engine, chunk)
                : engine.dimensions().get(0);
    }

    // The owner's first input bus (or first inventory) when input, the first output bus (or first
    // inventory) otherwise; null when the owner has none.
    private OcEngineInventoryInstance busOf(@NonNull OcEngineFactoryInstance factory, boolean input) {
        return busOfOwner(factory.getOwner(), input);
    }

    private OcEngineInventoryInstance busOf(@NonNull OcEngineBuilderInstance builder, boolean input) {
        return busOfOwner(builder.getOwner(), input);
    }

    private OcEngineInventoryInstance busOfOwner(Object owner, boolean input) {
        if (owner instanceof OcEngineEntityInstance entity && !entity.getInventories().isEmpty()) {
            return pickBus(entity.getInventories(), input);
        }
        if (owner instanceof OcEngineBuildingInstance building && !building.getInventories().isEmpty()) {
            return pickBus(building.getInventories(), input);
        }
        return null;
    }

    private OcEngineInventoryInstance pickBus(
            @NonNull OccObservableList<OcEngineApiInventoryInstance> inventories,
            boolean input) {
        for (OcEngineApiInventoryInstance candidate : inventories) {
            if (input ? candidate.getType().isInputBus() : candidate.getType().isOutputBus()) {
                return (OcEngineInventoryInstance) candidate;
            }
        }
        return (OcEngineInventoryInstance) inventories.get(0);
    }

    static long chunkX(long tileX) {
        return Math.floorDiv(tileX, OcEngineChunk.DEFAULT_WIDTH);
    }

    static long chunkY(long tileY) {
        return Math.floorDiv(tileY, OcEngineChunk.DEFAULT_HEIGHT);
    }

    // Zero helper for tests that need an explicit zero amount.
    @NonNull
    public OcGggIntegerNumber zero() {
        return OcEngineAmounts.ZERO;
    }
}
