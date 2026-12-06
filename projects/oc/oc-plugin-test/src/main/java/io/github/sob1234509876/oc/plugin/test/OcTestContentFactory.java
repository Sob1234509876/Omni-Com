package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineRegistry;
import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.OcEngineTile;
import io.github.sob1234509876.oc.engine.OcEngineWeather;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTile;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTileTag;
import io.github.sob1234509876.oc.engine.api.gt.EntityType;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityTag;
import io.github.sob1234509876.oc.engine.api.gt.logistic.OcEngineApiPipe;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemTag;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiPortal;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiWeather;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiEntityRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiBullet;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;
import io.github.sob1234509876.oc.engine.gt.OcEngineAction;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrier;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityTag;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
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
import io.github.sob1234509876.oc.engine.gt.team.OcEngineTeams;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineAntiBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret;
import io.github.sob1234509876.oc.plugin.test.render.OcTestAnimatedRender;
import io.github.sob1234509876.oc.plugin.test.render.OcTestSingleColorRender;
import io.github.sob1234509876.oc.plugin.test.render.OcTestTankRender;
import lombok.NonNull;
import lombok.experimental.UtilityClass;

// The test content set builder: classic values ported verbatim from the old oc-server
// default content under the current naming (the player is engineer and fighter alike, the
// base truck hauls, the crew tag filters), plus extension content so every engine content
// path has a carrier: tiles, entity tags, carriers, builders, turrets, anti bullets, pipes,
// portals, actions, weathers and the three plugin written render forms.
//
// The engine seeds an empty registry per content kind except tiles and tile tags (its six
// noise tiles are generator internals, not registry content), so this factory adds those
// two registries itself before filling them — the registries map is the observable
// registry-of-registries plugins may extend.
//
// Every call builds a fresh content graph with no shared objects, so several engines can
// register from one plugin instance without leaking mutable types across runs.
@UtilityClass
public class OcTestContentFactory {

    // Classic registry keys.
    public static final String METAL_TAG_NAME = "metal";
    public static final String RAW_TAG_NAME = "raw";
    public static final String IRON_ORE_ITEM_NAME = "iron-ore";
    public static final String IRON_INGOT_ITEM_NAME = "iron-ingot";
    public static final String SMELT_IRON_RECIPE_NAME = "smelt-iron";
    public static final String PLAYER_ENTITY_NAME = "player";
    public static final String WAREHOUSE_BUILDING_NAME = "warehouse";
    public static final String BUILD_WAREHOUSE_RECIPE_NAME = "build-warehouse";
    public static final String TRAIN_PLAYER_RECIPE_NAME = "train-player";
    public static final String RECYCLE_ACTION_NAME = "recycle";
    public static final String RAIN_WEATHER_NAME = "rain";
    public static final String SUN_WEATHER_NAME = "sun";

    // Extension registry keys.
    public static final String ROAD_TILE_NAME = "road";
    public static final String GRASS_TILE_NAME = "grass";
    public static final String WATER_TILE_NAME = "water";
    public static final String LAND_TILE_TAG_NAME = "land";
    public static final String WATER_TILE_TAG_NAME = "water";
    public static final String BUILDABLE_TILE_TAG_NAME = "buildable";
    public static final String CREW_TAG_NAME = "crew";
    public static final String BASE_TRUCK_ENTITY_NAME = "base-truck";
    public static final String BUILDER_UNIT_ENTITY_NAME = "builder-unit";
    public static final String SOLDIER_ENTITY_NAME = "soldier";
    public static final String TANK_ENTITY_NAME = "tank";
    public static final String TURRET_POST_BUILDING_NAME = "turret-post";
    public static final String IRON_MINE_BUILDING_NAME = "iron-mine";
    public static final String SMELTER_BUILDING_NAME = "smelter";
    public static final String CANNON_TURRET_NAME = "cannon-turret";
    public static final String CANNON_SHELL_BULLET_NAME = "cannon-shell";
    public static final String TANK_CANNON_TURRET_NAME = "tank-cannon";
    public static final String TANK_SHELL_BULLET_NAME = "tank-shell";
    public static final String LASER_DEFENSE_ANTIBULLET_NAME = "laser-defense";
    public static final String IRON_PIPE_NAME = "iron-pipe";
    public static final String GATE_PORTAL_NAME = "gate";
    public static final String STORM_WEATHER_NAME = "storm";

    // The smelter's flat fill look (the plugin written single color render form).
    public static final String SMELTER_COLOR = "#8a4b20";

    // Builds the whole content graph and puts every entry under its name. The runnable is
    // the recycle action's effect; the plugin passes its own counter increment so a test
    // can observe the ACTION order completion through the plugin instance.
    public void register(@NonNull OcEngine engine, @NonNull Runnable recycleLogic) {
        engine.getRegistries().put(OcEngineApiTile.class, new OcEngineRegistry<>());
        engine.getRegistries().put(OcEngineApiTileTag.class, new OcEngineRegistry<>());

        // Item tags: the classic filter vocabulary.
        var metalTag = new OcEngineItemTag(METAL_TAG_NAME, "Refined metal goods.", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
        var rawTag = new OcEngineItemTag(RAW_TAG_NAME, "Unprocessed raw resources.", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);

        // Items: ore carries both tags, the ingot only the refined one.
        var ironOre = new OcEngineItem(IRON_ORE_ITEM_NAME, "Raw iron ore dug from the ground.",
                0L, OcEngineTextures.DEFAULT_TEXTURE);
        ironOre.getTags().add(metalTag);
        ironOre.getTags().add(rawTag);
        var ironIngot = new OcEngineItem(IRON_INGOT_ITEM_NAME, "A smelted bar of iron.", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
        ironIngot.getTags().add(metalTag);

        var smeltIron = new OcEngineRecipe(SMELT_IRON_RECIPE_NAME,
                "Two ore batches become one ingot.", 0L);
        smeltIron.getInput().add(OcEngineItemStack.of(ironOre, OcEngineAmounts.natural(2L)));
        smeltIron.getOutput().add(OcEngineItemStack.of(ironIngot, OcEngineAmounts.natural(1L)));

        // The player: engineer and fighter in one unit, the absolute ally. One cargo bag,
        // one construction arm (the build path) and one skill (the recycle action, which the
        // ACTION order path runs).
        var player = new OcEngineEntity(PLAYER_ENTITY_NAME,
                "The player's controllable unit: engineer and fighter alike.", 0L);
        player.setMaxSpeed(2d);
        player.setRadius(0.3d);
        player.setMaxHealth(OcEngineAmounts.natural(100L));
        player.setMaxShield(OcEngineAmounts.ZERO);
        player.setTeam(OcEngineTeams.ALLY);
        var playerBag = new OcEngineInventory("player-bag", "Everything the player carries.", 0L);
        playerBag.setInputBus(true);
        playerBag.setOutputBus(true);
        playerBag.setSize(OcEngineAmounts.natural(1000L));
        player.getInventories().add(playerBag);
        var playerArm = new OcEngineBuilder("builder-arm", "The player's construction arm.", 0L);
        playerArm.setSpeed(OcEngineAmounts.natural(5L));
        player.getBuilders().add(playerArm);
        var recycle = new OcEngineAction(RECYCLE_ACTION_NAME, "Recycles nearby scrap.", 0L,
                recycleLogic);
        player.getActions().add(recycle);

        // The warehouse: storage floor plus the assembly line that trains entities.
        var warehouse = new OcEngineBuilding(WAREHOUSE_BUILDING_NAME,
                "A two by two storage and assembly hall.", 0L);
        warehouse.setWidth(2);
        warehouse.setHeight(2);
        warehouse.setMaxHealth(OcEngineAmounts.natural(500L));
        var warehouseStock = new OcEngineInventory("warehouse-stock",
                "The warehouse storage floor.", 0L);
        warehouseStock.setInputBus(true);
        warehouseStock.setOutputBus(true);
        warehouseStock.setSize(OcEngineAmounts.natural(10000L));
        warehouse.getInventories().add(warehouseStock);
        var assembler = new OcEngineFactory("warehouse-assembler",
                "The warehouse assembly line.", 0L);
        assembler.setBatchSize(OcEngineAmounts.ONE);
        assembler.setSpeedMultiplier(OcEngineAmounts.ONE);
        warehouse.getFactories().add(assembler);
        // Tile surface semantics as content data: the warehouse wants buildable ground (the
        // engine records the list but does not enforce it yet).
        var landTag = new OcTestTileTag(LAND_TILE_TAG_NAME,
                "Ground units may stand here.", 0L, OcEngineTextures.DEFAULT_TEXTURE);
        var waterTag = new OcTestTileTag(WATER_TILE_TAG_NAME,
                "Open water; ground units and buildings stay out.", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
        var buildableTag = new OcTestTileTag(BUILDABLE_TILE_TAG_NAME,
                "Buildings may stand here.", 0L, OcEngineTextures.DEFAULT_TEXTURE);
        warehouse.getTilesCanBeOn().add(buildableTag);

        var buildWarehouse = new OcEngineBuildRecipe(BUILD_WAREHOUSE_RECIPE_NAME,
                "Two ore raise one warehouse.", 0L, warehouse);
        buildWarehouse.getInput()
                .add(OcEngineItemStack.of(ironOre, OcEngineAmounts.natural(2L)));

        // The TRAIN recipe slot: free training of one player unit.
        var trainPlayer = new OcEngineEntityRecipe(TRAIN_PLAYER_RECIPE_NAME,
                "Trains one player unit.", 0L, player);

        // Weathers: the classic rain, the extension storm and the clear sky sun.
        var rain = new OcEngineWeather(RAIN_WEATHER_NAME, "Rain wetens the land.", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
        var storm = new OcEngineWeather(STORM_WEATHER_NAME, "A storm batters the land.", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
        var sun = new OcEngineWeather(SUN_WEATHER_NAME, "A clear sky over open land.", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);

        // The three content tiles: dirt road and grass carry the land tag, grass alone adds
        // the buildable one, and water stays off both (its water tag names it as the blocked
        // surface the engine passability already keys on through the tile name).
        var road = new OcEngineTile(ROAD_TILE_NAME, "A packed dirt road over open ground.", 0L,
                "#8b6f47");
        road.getTags().add(landTag);
        var grass = new OcEngineTile(GRASS_TILE_NAME, "Open grassland ready for building.", 0L,
                "#7cb342");
        grass.getTags().add(landTag);
        grass.getTags().add(buildableTag);
        var water = new OcEngineTile(WATER_TILE_NAME, "Deep water; impassable terrain.", 0L,
                "#2196f3");
        water.getTags().add(waterTag);

        // The entity tag the carrier and portal filters match on.
        var crewTag = new OcEngineEntityTag(CREW_TAG_NAME,
                "Marks units a truck bed accepts.", 0L, OcEngineTextures.DEFAULT_TEXTURE);

        // The turret pairs: shared blueprints mounted on the soldier, the tank and the
        // turret post, registered under their names.
        var cannonShell = new OcEngineBullet(CANNON_SHELL_BULLET_NAME,
                "A heavy shell with a long flight budget.", 0L);
        cannonShell.setDamage(OcEngineAmounts.natural(25L));
        cannonShell.setSpeed(5d);
        cannonShell.setPowerNeededToDestroy(OcEngineAmounts.natural(10L));
        cannonShell.setLifespan(100L);
        var cannonTurret = new OcEngineTurret(CANNON_TURRET_NAME,
                "A cannon firing heavy shells.", 0L, cannonShell);
        cannonTurret.setTicksPerAttack(5);
        // The tank shell carries an area share around the impact: half the direct damage
        // splashes onto whatever stands near the hit point.
        var tankShell = new OcEngineBullet(TANK_SHELL_BULLET_NAME,
                "A tank shell with a splash payload.", 0L);
        tankShell.setDamage(OcEngineAmounts.natural(60L));
        tankShell.setSpeed(4d);
        tankShell.setSplashDamage(OcEngineAmounts.natural(2L));
        tankShell.setPowerNeededToDestroy(OcEngineAmounts.natural(20L));
        tankShell.setLifespan(120L);
        var tankCannon = new OcEngineTurret(TANK_CANNON_TURRET_NAME,
                "A tank cannon firing splash shells.", 0L, tankShell);
        tankCannon.setTicksPerAttack(10);

        // The anti bullet battery: the Rust style laser defense — a close range battery that
        // burns incoming shells out of the sky.
        var laserDefense = new OcEngineAntiBullet(LASER_DEFENSE_ANTIBULLET_NAME,
                "A Rust style laser defense that shreds incoming shells.", 0L);
        laserDefense.setRange(6d);
        laserDefense.setMaxPower(OcEngineAmounts.natural(50L));
        laserDefense.setPowerRegenerateRate(OcEngineAmounts.natural(5L));

        // The base truck: the supply vehicle with one carrier component whose white list
        // only accepts crew tagged entities (the HasFilter path), plus its own bag.
        var baseTruck = new OcEngineEntity(BASE_TRUCK_ENTITY_NAME,
                "A base truck that carries tagged units.", 0L);
        baseTruck.setEntityType(EntityType.PASSIVE);
        baseTruck.setMaxSpeed(2d);
        baseTruck.setRadius(0.3d);
        baseTruck.setMaxHealth(OcEngineAmounts.natural(50L));
        baseTruck.setMaxShield(OcEngineAmounts.ZERO);
        baseTruck.getTags().add(crewTag);
        baseTruck.getTilesCanBeOn().add(landTag);
        var truckBed = new OcEngineCarrier("truck-bed", "The base truck's cargo bed.", 0L);
        truckBed.setMaxSize(OcEngineAmounts.natural(100L));
        truckBed.getEntityWhiteList().add(crewTag);
        baseTruck.getCarriers().add(truckBed);
        var truckBag = new OcEngineInventory("base-truck-bag", "The base truck's cargo bag.",
                0L);
        truckBag.setInputBus(true);
        truckBag.setOutputBus(true);
        truckBag.setSize(OcEngineAmounts.natural(500L));
        baseTruck.getInventories().add(truckBag);

        // The builder unit: the entity side of the BUILD path.
        var builderUnit = new OcEngineEntity(BUILDER_UNIT_ENTITY_NAME,
                "A unit that raises buildings from build recipes.", 0L);
        builderUnit.setEntityType(EntityType.PASSIVE);
        builderUnit.setMaxSpeed(1d);
        builderUnit.setRadius(0.3d);
        builderUnit.setMaxHealth(OcEngineAmounts.natural(50L));
        builderUnit.setMaxShield(OcEngineAmounts.ZERO);
        var builderArm = new OcEngineBuilder("builder-arm", "The unit's construction arm.", 0L);
        builderArm.setSpeed(OcEngineAmounts.natural(5L));
        builderUnit.getBuilders().add(builderArm);
        var builderBag = new OcEngineInventory("builder-bag", "The builder's material bag.", 0L);
        builderBag.setInputBus(true);
        builderBag.setOutputBus(true);
        builderBag.setSize(OcEngineAmounts.natural(200L));
        builderUnit.getInventories().add(builderBag);

        // The soldier: the combat path carrier, animated through the plugin's script render.
        var soldier = new OcEngineEntity(SOLDIER_ENTITY_NAME,
                "A line infantry unit with a cannon.", 0L);
        soldier.setEntityType(EntityType.SOLDIER);
        soldier.setMaxSpeed(3d);
        soldier.setRadius(0.3d);
        soldier.setMaxHealth(OcEngineAmounts.natural(200L));
        soldier.setMaxShield(OcEngineAmounts.ZERO);
        soldier.getTurrets().add(cannonTurret);
        soldier.setRender(OcTestAnimatedRender.getInstance());

        // The tank: the heavy combat unit rendered by the plugin's own render form — hull
        // and turret sprites, with a set-environment command swinging the turret layer to
        // the rotation the combat system writes on the turret instance.
        var tank = new OcEngineEntity(TANK_ENTITY_NAME,
                "An armored tank with a splash cannon.", 0L);
        tank.setEntityType(EntityType.SOLDIER);
        tank.setMaxSpeed(1d);
        tank.setRadius(0.5d);
        tank.setMaxHealth(OcEngineAmounts.natural(500L));
        tank.setMaxShield(OcEngineAmounts.ZERO);
        tank.getTurrets().add(tankCannon);
        tank.setRender(OcTestTankRender.getInstance());

        // The turret post: the building side of the turret and anti bullet paths.
        var turretPost = new OcEngineBuilding(TURRET_POST_BUILDING_NAME,
                "A one by one cannon emplacement with laser defense.", 0L);
        turretPost.setMaxHealth(OcEngineAmounts.natural(300L));
        turretPost.getTurrets().add(cannonTurret);
        turretPost.getAntiBullet().add(laserDefense);

        // The iron mine: a one by one hole in the ground with its own stock floor. The
        // auto production is not content data but the plugin's iron mine task (submitted in
        // onRegister), which feeds this inventory one ore per sweep.
        var ironMine = new OcEngineBuilding(IRON_MINE_BUILDING_NAME,
                "A one by one mine that fills its stock with ore on its own.", 0L);
        ironMine.setMaxHealth(OcEngineAmounts.natural(200L));
        var mineStock = new OcEngineInventory("mine-stock",
                "The mine's ore stock, fed by the mine task.", 0L);
        mineStock.setInputBus(true);
        mineStock.setOutputBus(true);
        mineStock.setSize(OcEngineAmounts.natural(500L));
        ironMine.getInventories().add(mineStock);

        // The smelter: the production path on a building, rendered flat colored, and the
        // recipe user the smelt-iron recipe hangs on.
        var smelter = new OcEngineBuilding(SMELTER_BUILDING_NAME,
                "A two by two furnace that runs smelting recipes.", 0L);
        smelter.setWidth(2);
        smelter.setHeight(2);
        smelter.setMaxHealth(OcEngineAmounts.natural(400L));
        var smelterStock = new OcEngineInventory("smelter-stock", "The smelter's charge floor.",
                0L);
        smelterStock.setInputBus(true);
        smelterStock.setOutputBus(true);
        smelterStock.setSize(OcEngineAmounts.natural(500L));
        smelter.getInventories().add(smelterStock);
        var smelterAssembler = new OcEngineFactory("smelter-assembler",
                "The smelter's batch line.", 0L);
        smelterAssembler.setBatchSize(OcEngineAmounts.ONE);
        smelterAssembler.setSpeedMultiplier(OcEngineAmounts.ONE);
        smelter.getFactories().add(smelterAssembler);
        smelter.setRender(OcTestSingleColorRender.of(SMELTER_COLOR));
        smeltIron.getRecipeUsers().add(smelterAssembler);

        // The logistic pair: pipe flow budget and the portal with a crew filter.
        var ironPipe = new OcEnginePipe(IRON_PIPE_NAME, "A pipe with a ten item flow budget.",
                0L);
        ironPipe.setMaxFlow(OcEngineAmounts.natural(10L));
        ironPipe.setFlowRegenerationRate(OcEngineAmounts.natural(3L));
        var gate = new OcEnginePortal(GATE_PORTAL_NAME,
                "A gate that only crew tagged units may pass.", 0L);
        gate.setMaxFlow(OcEngineAmounts.natural(20L));
        gate.setFlowRegenerationRate(OcEngineAmounts.natural(5L));
        gate.setRate(5);
        gate.getEntityWhiteList().add(crewTag);

        // Every entry under its own name, the registry key contract.
        engine.registryOf(OcEngineApiItemTag.class).put(metalTag.getName(), metalTag);
        engine.registryOf(OcEngineApiItemTag.class).put(rawTag.getName(), rawTag);
        engine.registryOf(OcEngineApiItem.class).put(ironOre.getName(), ironOre);
        engine.registryOf(OcEngineApiItem.class).put(ironIngot.getName(), ironIngot);
        engine.registryOf(OcEngineApiRecipe.class).put(smeltIron.getName(), smeltIron);
        engine.registryOf(OcEngineApiEntity.class).put(player.getName(), player);
        engine.registryOf(OcEngineApiBuilding.class).put(warehouse.getName(), warehouse);
        engine.registryOf(OcEngineApiBuildRecipe.class)
                .put(buildWarehouse.getName(), buildWarehouse);
        engine.registryOf(OcEngineApiEntityRecipe.class).put(trainPlayer.getName(), trainPlayer);
        engine.registryOf(OcEngineApiWeather.class).put(rain.getName(), rain);
        engine.registryOf(OcEngineApiWeather.class).put(storm.getName(), storm);
        engine.registryOf(OcEngineApiWeather.class).put(sun.getName(), sun);
        engine.registryOf(OcEngineApiTileTag.class).put(landTag.getName(), landTag);
        engine.registryOf(OcEngineApiTileTag.class).put(waterTag.getName(), waterTag);
        engine.registryOf(OcEngineApiTileTag.class).put(buildableTag.getName(), buildableTag);
        engine.registryOf(OcEngineApiTile.class).put(road.getName(), road);
        engine.registryOf(OcEngineApiTile.class).put(grass.getName(), grass);
        engine.registryOf(OcEngineApiTile.class).put(water.getName(), water);
        engine.registryOf(OcEngineApiEntityTag.class).put(crewTag.getName(), crewTag);
        engine.registryOf(OcEngineApiEntity.class).put(baseTruck.getName(), baseTruck);
        engine.registryOf(OcEngineApiEntity.class).put(builderUnit.getName(), builderUnit);
        engine.registryOf(OcEngineApiEntity.class).put(soldier.getName(), soldier);
        engine.registryOf(OcEngineApiEntity.class).put(tank.getName(), tank);
        engine.registryOf(OcEngineApiBuilding.class).put(turretPost.getName(), turretPost);
        engine.registryOf(OcEngineApiBuilding.class).put(ironMine.getName(), ironMine);
        engine.registryOf(OcEngineApiBuilding.class).put(smelter.getName(), smelter);
        engine.registryOf(OcEngineApiTurret.class).put(cannonTurret.getName(), cannonTurret);
        engine.registryOf(OcEngineApiTurret.class).put(tankCannon.getName(), tankCannon);
        engine.registryOf(OcEngineApiBullet.class).put(cannonShell.getName(), cannonShell);
        engine.registryOf(OcEngineApiBullet.class).put(tankShell.getName(), tankShell);
        engine.registryOf(io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBullet.class)
                .put(laserDefense.getName(), laserDefense);
        engine.registryOf(OcEngineApiPipe.class).put(ironPipe.getName(), ironPipe);
        engine.registryOf(OcEngineApiPortal.class).put(gate.getName(), gate);
    }
}
