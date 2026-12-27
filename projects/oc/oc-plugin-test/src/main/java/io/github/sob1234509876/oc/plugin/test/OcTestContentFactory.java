package io.github.sob1234509876.oc.plugin.test;


import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineLanguagePack;
import io.github.sob1234509876.oc.engine.OcEngineMap;
import io.github.sob1234509876.oc.engine.OcEngineWeather;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTile;
import io.github.sob1234509876.oc.engine.api.OcEngineApiTileTag;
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
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiTeam;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiBullet;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilder;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineAntiBullet;
import io.github.sob1234509876.oc.engine.sim.OcEngineDeterministicRandom;
import io.github.sob1234509876.oc.engine.sim.OcEngineNoiseChunkGenerator;
import io.github.sob1234509876.oc.plugin.test.type.OcTestArsenalAssembler;
import io.github.sob1234509876.oc.plugin.test.type.OcTestArsenalBuilding;
import io.github.sob1234509876.oc.plugin.test.type.OcTestBaseTruckEntity;
import io.github.sob1234509876.oc.plugin.test.type.OcTestBuildArsenalRecipe;
import io.github.sob1234509876.oc.plugin.test.type.OcTestBuildGateRecipe;
import io.github.sob1234509876.oc.plugin.test.type.OcTestBuildIronMineRecipe;
import io.github.sob1234509876.oc.plugin.test.type.OcTestBuildSmelterRecipe;
import io.github.sob1234509876.oc.plugin.test.type.OcTestBuildTurretPostRecipe;
import io.github.sob1234509876.oc.plugin.test.type.OcTestBuildWarehouseRecipe;
import io.github.sob1234509876.oc.plugin.test.type.OcTestBuildableTileTag;
import io.github.sob1234509876.oc.plugin.test.type.OcTestBuilderUnitArm;
import io.github.sob1234509876.oc.plugin.test.type.OcTestBuilderUnitEntity;
import io.github.sob1234509876.oc.plugin.test.type.OcTestCannonShellBullet;
import io.github.sob1234509876.oc.plugin.test.type.OcTestCannonTurret;
import io.github.sob1234509876.oc.plugin.test.type.OcTestPostCannonTurret;
import io.github.sob1234509876.oc.plugin.test.type.OcTestClawSwipeBullet;
import io.github.sob1234509876.oc.plugin.test.type.OcTestCrewEntityTag;
import io.github.sob1234509876.oc.plugin.test.type.OcTestDemonEntity;
import io.github.sob1234509876.oc.plugin.test.type.OcTestGatePortal;
import io.github.sob1234509876.oc.plugin.test.type.OcTestGateSiteBuilding;
import io.github.sob1234509876.oc.plugin.test.type.OcTestGrassTile;
import io.github.sob1234509876.oc.plugin.test.type.OcTestHellfireBullet;
import io.github.sob1234509876.oc.plugin.test.type.OcTestHellfireTurret;
import io.github.sob1234509876.oc.plugin.test.type.OcTestHellhoundEntity;
import io.github.sob1234509876.oc.plugin.test.type.OcTestInfernoWeather;
import io.github.sob1234509876.oc.plugin.test.type.OcTestIronIngotItem;
import io.github.sob1234509876.oc.plugin.test.type.OcTestIronMineBuilding;
import io.github.sob1234509876.oc.plugin.test.type.OcTestIronOreItem;
import io.github.sob1234509876.oc.plugin.test.type.OcTestIronPipe;
import io.github.sob1234509876.oc.plugin.test.type.OcTestLandTileTag;
import io.github.sob1234509876.oc.plugin.test.type.OcTestLaserDefenseAntiBullet;
import io.github.sob1234509876.oc.plugin.test.type.OcTestMetalItemTag;
import io.github.sob1234509876.oc.plugin.test.type.OcTestPlayerBuilderArm;
import io.github.sob1234509876.oc.plugin.test.type.OcTestPlayerEntity;
import io.github.sob1234509876.oc.plugin.test.type.OcTestRainWeather;
import io.github.sob1234509876.oc.plugin.test.type.OcTestRawItemTag;
import io.github.sob1234509876.oc.plugin.test.type.OcTestRoadTile;
import io.github.sob1234509876.oc.plugin.test.type.OcTestSidearmShellBullet;
import io.github.sob1234509876.oc.plugin.test.type.OcTestSidearmTurret;
import io.github.sob1234509876.oc.plugin.test.type.OcTestSmeltIronRecipe;
import io.github.sob1234509876.oc.plugin.test.type.OcTestSmelterAssembler;
import io.github.sob1234509876.oc.plugin.test.type.OcTestSmelterBuilding;
import io.github.sob1234509876.oc.plugin.test.type.OcTestSoldierEntity;
import io.github.sob1234509876.oc.plugin.test.type.OcTestStormWeather;
import io.github.sob1234509876.oc.plugin.test.type.OcTestSunWeather;
import io.github.sob1234509876.oc.plugin.test.type.OcTestTankCannonTurret;
import io.github.sob1234509876.oc.plugin.test.type.OcTestTankEntity;
import io.github.sob1234509876.oc.plugin.test.type.OcTestTankShellBullet;
import io.github.sob1234509876.oc.plugin.test.type.OcTestTrainBaseTruckRecipe;
import io.github.sob1234509876.oc.plugin.test.type.OcTestTrainEngineerRecipe;
import io.github.sob1234509876.oc.plugin.test.type.OcTestTrainPlayerRecipe;
import io.github.sob1234509876.oc.plugin.test.type.OcTestTrainSoldierRecipe;
import io.github.sob1234509876.oc.plugin.test.type.OcTestTrainTankRecipe;
import io.github.sob1234509876.oc.plugin.test.type.OcTestTurretPostBuilding;
import io.github.sob1234509876.oc.plugin.test.type.OcTestTypeContext;
import io.github.sob1234509876.oc.plugin.test.type.OcTestUndeadTeam;
import io.github.sob1234509876.oc.plugin.test.type.OcTestWarehouseBuilding;
import io.github.sob1234509876.oc.plugin.test.type.OcTestWaterTile;
import io.github.sob1234509876.oc.plugin.test.type.OcTestWaterTileTag;
import io.github.sob1234509876.oc.plugin.test.type.OcTestZombieClawTurret;
import io.github.sob1234509876.oc.plugin.test.type.OcTestZombieEntity;
import java.util.Locale;
import java.util.ResourceBundle;
import lombok.NonNull;
import lombok.experimental.UtilityClass;

// The test content set builder: classic values ported verbatim from the old oc-server
// default content under the current naming (the player is engineer and fighter alike, the
// base truck hauls, the crew tag filters), plus extension content so every engine content
// path has a carrier: tiles, tile tags, entity tags, carriers, builders, turrets, anti
// bullets, pipes, portals, actions, weathers and the three plugin written render forms.
//
// Identity is key shaped: a type's nameKey is its registry key AND its lang key at once,
// following the oc.testplugin.<kind>.<name> convention (the engine built-ins keep their
// oc.engine.* keys). The display texts live in the two language packs this factory also
// registers (lang/testplugin_zh_CN.properties and lang/testplugin_en_US.properties, loaded
// from this plugin's own classloader through the standard ResourceBundle contract); the
// zh-CN pack additionally carries the oc.engine.* keys so the engine built-ins read
// Chinese under the client's default language.
//
// Every concrete type lives in its own definition class under the type package; this
// factory only orchestrates: it calls the definitions' create methods in dependency order
// (the shared OcTestTypeContext hands later definitions the earlier types), wires the
// cross type links (the crew tag loop and the recipe users the arms mount), and then puts
// every entry under its key — in the same insertion order as before, which the registry's
// LinkedHashMap backing keeps meaningful.
//
// The engine seeds an empty registry per content kind — tiles and tile tags included, so
// this factory fills them through registryOf like every other kind and the build order
// ground check resolves the tags from the engine registries.
//
// Every call builds a fresh content graph with no shared objects, so several engines can
// register from one plugin instance without leaking mutable types across runs.
@UtilityClass
public class OcTestContentFactory {

    // The plugin's ResourceBundle base name (lang/testplugin_<locale>.properties inside this
    // jar) and the two languages it ships.
    public static final String BUNDLE_BASE_NAME = "lang.testplugin";
    public static final String LANGUAGE_ZH_CN = "zh-CN";
    public static final String LANGUAGE_EN_US = "en-US";

    // Compatibility aliases: the key definitions moved into the type package's definition
    // classes (each OcTestXxx.KEY), these constants keep the external references working.
    // The player entity, the warehouse building and the ore/ingot goods pair are the engine's
    // built-in content, so those keys delegate to the engine constants — the plugin enriches
    // the built-in registry entries instead of replacing them.
    public static final String METAL_TAG_KEY = OcTestMetalItemTag.KEY;
    public static final String RAW_TAG_KEY = OcTestRawItemTag.KEY;
    public static final String IRON_ORE_ITEM_KEY = OcEngine.IRON_ORE_ITEM_KEY;
    public static final String IRON_INGOT_ITEM_KEY = OcEngine.IRON_INGOT_ITEM_KEY;
    public static final String SMELT_IRON_RECIPE_KEY = OcTestSmeltIronRecipe.KEY;
    public static final String PLAYER_ENTITY_KEY = OcEngine.PLAYER_ENTITY_KEY;
    public static final String PLAYER_TEAM_KEY = OcPlayerFactionTeam.FACTION_NAME;
    public static final String WAREHOUSE_BUILDING_KEY = OcEngine.WAREHOUSE_BUILDING_KEY;
    public static final String BUILD_WAREHOUSE_RECIPE_KEY = OcTestBuildWarehouseRecipe.KEY;
    public static final String BUILD_SMELTER_RECIPE_KEY = OcTestBuildSmelterRecipe.KEY;
    public static final String BUILD_ARSENAL_RECIPE_KEY = OcTestBuildArsenalRecipe.KEY;
    public static final String BUILD_IRON_MINE_RECIPE_KEY = OcTestBuildIronMineRecipe.KEY;
    public static final String BUILD_TURRET_POST_RECIPE_KEY = OcTestBuildTurretPostRecipe.KEY;
    public static final String GATE_SITE_BUILDING_KEY = OcTestGateSiteBuilding.KEY;
    public static final String BUILD_GATE_RECIPE_KEY = OcTestBuildGateRecipe.KEY;
    public static final String TRAIN_SOLDIER_RECIPE_KEY = OcTestTrainSoldierRecipe.KEY;
    public static final String TRAIN_PLAYER_RECIPE_KEY = OcTestTrainPlayerRecipe.KEY;
    public static final String TRAIN_ENGINEER_RECIPE_KEY = OcTestTrainEngineerRecipe.KEY;
    public static final String TRAIN_TANK_RECIPE_KEY = OcTestTrainTankRecipe.KEY;
    public static final String TRAIN_BASE_TRUCK_RECIPE_KEY = OcTestTrainBaseTruckRecipe.KEY;
    public static final String RECYCLE_ACTION_KEY = OcTestPlayerEntity.RECYCLE_ACTION_KEY;
    public static final String RAIN_WEATHER_KEY = OcTestRainWeather.KEY;
    public static final String SUN_WEATHER_KEY = OcTestSunWeather.KEY;

    // Extension registry key aliases, same compatibility contract.
    public static final String ROAD_TILE_KEY = OcTestRoadTile.KEY;
    public static final String GRASS_TILE_KEY = OcTestGrassTile.KEY;
    public static final String WATER_TILE_KEY = OcTestWaterTile.KEY;
    public static final String LAND_TILE_TAG_KEY = OcTestLandTileTag.KEY;
    public static final String WATER_TILE_TAG_KEY = OcTestWaterTileTag.KEY;
    public static final String BUILDABLE_TILE_TAG_KEY = OcTestBuildableTileTag.KEY;
    public static final String CREW_TAG_KEY = OcTestCrewEntityTag.KEY;
    public static final String BASE_TRUCK_ENTITY_KEY = OcTestBaseTruckEntity.KEY;
    public static final String BUILDER_UNIT_ENTITY_KEY = OcTestBuilderUnitEntity.KEY;
    public static final String SOLDIER_ENTITY_KEY = OcTestSoldierEntity.KEY;
    public static final String TANK_ENTITY_KEY = OcTestTankEntity.KEY;
    public static final String TURRET_POST_BUILDING_KEY = OcTestTurretPostBuilding.KEY;
    public static final String IRON_MINE_BUILDING_KEY = OcTestIronMineBuilding.KEY;
    public static final String SMELTER_BUILDING_KEY = OcTestSmelterBuilding.KEY;
    public static final String ARSENAL_BUILDING_KEY = OcTestArsenalBuilding.KEY;
    public static final String ARSENAL_ASSEMBLER_KEY = OcTestArsenalAssembler.KEY;
    public static final String CANNON_TURRET_KEY = OcTestCannonTurret.KEY;
    public static final String CANNON_SHELL_BULLET_KEY = OcTestCannonShellBullet.KEY;
    public static final String TANK_CANNON_TURRET_KEY = OcTestTankCannonTurret.KEY;
    public static final String TANK_SHELL_BULLET_KEY = OcTestTankShellBullet.KEY;
    public static final String SIDEARM_SHELL_BULLET_KEY = OcTestSidearmShellBullet.KEY;
    public static final String PLAYER_SIDEARM_TURRET_KEY = OcTestSidearmTurret.KEY;
    public static final String CLAW_SWIPE_BULLET_KEY = OcTestClawSwipeBullet.KEY;
    public static final String ZOMBIE_CLAW_TURRET_KEY = OcTestZombieClawTurret.KEY;
    public static final String LASER_DEFENSE_ANTIBULLET_KEY = OcTestLaserDefenseAntiBullet.KEY;
    public static final String IRON_PIPE_KEY = OcTestIronPipe.KEY;
    public static final String GATE_PORTAL_KEY = OcTestGatePortal.KEY;
    public static final String STORM_WEATHER_KEY = OcTestStormWeather.KEY;

    // Hostile life registry key aliases, same compatibility contract.
    public static final String UNDEAD_TEAM_KEY = OcTestUndeadTeam.KEY;
    public static final String ZOMBIE_ENTITY_KEY = OcTestZombieEntity.KEY;
    public static final String DEMON_ENTITY_KEY = OcTestDemonEntity.KEY;
    public static final String HELLHOUND_ENTITY_KEY = OcTestHellhoundEntity.KEY;
    public static final String HELLFIRE_TURRET_KEY = OcTestHellfireTurret.KEY;
    public static final String HELLFIRE_BULLET_KEY = OcTestHellfireBullet.KEY;
    public static final String INFERNO_WEATHER_KEY = OcTestInfernoWeather.KEY;

    // The underworld registry keys: the second map the plugin hangs its hell dimension on. The
    // names live on the engine (the server's palette logic keys on them), so they delegate.
    public static final String HELL_MAP_NAME = OcEngine.HELL_MAP_NAME;
    public static final String HELL_DIMENSION_NAME = OcEngine.HELL_DIMENSION_NAME;

    // The smelter's flat fill look (the plugin written single color render form).
    public static final String SMELTER_COLOR = OcTestSmelterBuilding.COLOR;

    // The plugin's two language packs: zh-CN and en-US, loaded from this plugin's own jar
    // through the standard ResourceBundle contract (the classloader sees lang/testplugin_<locale>.
    // properties). Both cover every plugin key and the oc.engine.* built-ins — the en-US pack
    // replaces the engine built-in one wholesale (later registration wins in the i18n
    // registry), so it must carry the engine keys to keep them resolvable.
    public void registerLanguagePacks(@NonNull OcEngine engine) {
        var loader = OcTestContentFactory.class.getClassLoader();
        var zhCn = new OcEngineLanguagePack(LANGUAGE_ZH_CN, 0L, ResourceBundle.getBundle(
                BUNDLE_BASE_NAME, Locale.forLanguageTag(LANGUAGE_ZH_CN), loader));
        var enUs = new OcEngineLanguagePack(LANGUAGE_EN_US, 0L, ResourceBundle.getBundle(
                BUNDLE_BASE_NAME, Locale.forLanguageTag(LANGUAGE_EN_US), loader));
        engine.i18nRegistry().register(zhCn);
        engine.i18nRegistry().register(enUs);
    }

    // Builds the whole content graph and puts every entry under its key. The runnable is
    // the recycle action's effect; the plugin passes its own counter increment so a test
    // can observe the ACTION order completion through the plugin instance.
    public void register(@NonNull OcEngine engine, @NonNull Runnable recycleLogic) {
        var context = new OcTestTypeContext(engine, recycleLogic);

        // The player faction: the plugin's own team for the living side (the absolute ally team
        // stays a template), hostile to the undead by key and allied with its own bodies.
        var playerFaction = new OcPlayerFactionTeam();
        context.put(OcPlayerFactionTeam.class, playerFaction);

        // Item tags: the classic filter vocabulary.
        var metalTag = OcTestMetalItemTag.create(context);
        var rawTag = OcTestRawItemTag.create(context);

        // Items: the engine ships the ore/ingot pair as built-in starting goods, so the plugin
        // enriches those registry entries in place — the filter tags and the approved draft
        // icons — instead of replacing them with its own copies.
        var ironOre = OcTestIronOreItem.create(context);
        var ironIngot = OcTestIronIngotItem.create(context);

        var smeltIron = OcTestSmeltIronRecipe.create(context);

        // The player's sidearm: the weapon half of the ATTACK path.
        var sidearmShell = OcTestSidearmShellBullet.create(context);
        var sidearm = OcTestSidearmTurret.create(context);
        var playerArm = OcTestPlayerBuilderArm.create(context);
        var player = OcTestPlayerEntity.create(context);

        // The arsenal assembly line (the only unit factory now) and the tile surface tags the
        // ground checks resolve.
        var arsenalAssembler = OcTestArsenalAssembler.create(context);
        var landTag = OcTestLandTileTag.create(context);
        var waterTag = OcTestWaterTileTag.create(context);
        var buildableTag = OcTestBuildableTileTag.create(context);

        // The warehouse: the engine's built-in storage hall enriched with the draft art and the
        // buildable ground constraint — pure storage, it trains nothing.
        var warehouse = OcTestWarehouseBuilding.create(context);

        var buildWarehouse = OcTestBuildWarehouseRecipe.create(context);

        // The arsenal: the military factory that assembles every player-faction unit, plus its
        // BUILD recipe.
        var arsenal = OcTestArsenalBuilding.create(context);
        var buildArsenal = OcTestBuildArsenalRecipe.create(context);

        // The TRAIN recipe slot: free training of one player unit, mounted on the arsenal
        // assembler — the recipe user contract that makes the assembly line offer it.
        var trainPlayer = OcTestTrainPlayerRecipe.create(context);

        // Weathers: the classic rain, the extension storm and the clear sky sun.
        var rain = OcTestRainWeather.create(context);
        var storm = OcTestStormWeather.create(context);
        var sun = OcTestSunWeather.create(context);

        // The three content tiles: dirt road and grass carry the land tag, grass alone adds
        // the buildable one, and water stays off both.
        var road = OcTestRoadTile.create(context);
        var grass = OcTestGrassTile.create(context);
        var water = OcTestWaterTile.create(context);

        // The entity tag the carrier and portal filters match on.
        var crewTag = OcTestCrewEntityTag.create(context);

        // The turret pairs: shared blueprints mounted on the soldier, the tank and the
        // turret post, registered under their keys.
        var cannonShell = OcTestCannonShellBullet.create(context);
        var cannonTurret = OcTestCannonTurret.create(context);
        var postCannon = OcTestPostCannonTurret.create(context);
        var tankShell = OcTestTankShellBullet.create(context);
        var tankCannon = OcTestTankCannonTurret.create(context);

        // The anti bullet battery: the Rust style laser defense — a close range battery that
        // burns incoming shells out of the sky.
        var laserDefense = OcTestLaserDefenseAntiBullet.create(context);

        // The base truck: the supply vehicle with one carrier component whose white list
        // only accepts crew tagged entities (the HasFilter path), plus its own bag.
        var baseTruck = OcTestBaseTruckEntity.create(context);

        // The base truck's TRAIN recipe: ten ingots and twenty ore per truck — the one existing
        // unit that had no recipe until now.
        var trainBaseTruck = OcTestTrainBaseTruckRecipe.create(context);

        // The builder unit: the entity side of the BUILD path.
        var builderArm = OcTestBuilderUnitArm.create(context);
        var builderUnit = OcTestBuilderUnitEntity.create(context);

        // The engineer's TRAIN recipe: five ore batches train one builder unit.
        var trainEngineer = OcTestTrainEngineerRecipe.create(context);

        // The soldier: the combat path carrier on the player faction, animated through the
        // plugin's script render.
        var soldier = OcTestSoldierEntity.create(context);

        // The tank: the heavy combat unit rendered by the plugin's own render form — hull
        // and turret sprites.
        var tank = OcTestTankEntity.create(context);

        // Every player-faction body counts as crew: the gate portal's whitelist admits exactly
        // these, so every unit the player commands can cross while the undead stay locked out
        // on both sides of the pair. (Previously only the base truck carried the tag, which
        // locked the player's own units out of hell.)
        for (var crewBody : new OcEngineEntity[]{player, builderUnit, soldier, tank}) {
            crewBody.getTags().add(crewTag);
        }

        // The turret post: the building side of the turret and anti bullet paths.
        var turretPost = OcTestTurretPostBuilding.create(context);

        // The iron mine: a one by one hole in the ground with its own stock floor.
        var ironMine = OcTestIronMineBuilding.create(context);

        // The smelter: the production path on a building, rendered flat colored, and the
        // recipe user the smelt-iron recipe hangs on.
        var smelterAssembler = OcTestSmelterAssembler.create(context);
        var smelter = OcTestSmelterBuilding.create(context);
        smeltIron.getRecipeUsers().add(smelterAssembler);

        // The tank's and soldier's TRAIN recipes, mounted on the arsenal assembler next to the
        // player, engineer and base truck recipes so the whole army assembles in one place.
        var trainTank = OcTestTrainTankRecipe.create(context);
        var trainSoldier = OcTestTrainSoldierRecipe.create(context);

        // The iron mine's and the turret post's BUILD recipes.
        var buildIronMine = OcTestBuildIronMineRecipe.create(context);
        var buildTurretPost = OcTestBuildTurretPostRecipe.create(context);

        // The smelter's and the arsenal's BUILD recipes: ten ore raise one smelter, ten ingots
        // plus ten ore raise the arsenal — the engineer's construction menu grows past the
        // warehouse. The build recipes' users are the builder arms: both the player's
        // construction arm and the builder unit's arm raise every building.
        var buildSmelter = OcTestBuildSmelterRecipe.create(context);
        buildWarehouse.getRecipeUsers().add(playerArm);
        buildWarehouse.getRecipeUsers().add(builderArm);
        buildSmelter.getRecipeUsers().add(playerArm);
        buildSmelter.getRecipeUsers().add(builderArm);
        buildArsenal.getRecipeUsers().add(playerArm);
        buildArsenal.getRecipeUsers().add(builderArm);
        for (var arm : new OcEngineBuilder[]{playerArm, builderArm}) {
            buildIronMine.getRecipeUsers().add(arm);
            buildTurretPost.getRecipeUsers().add(arm);
        }

        // The logistic pair: pipe flow budget and the portal with a crew filter, both with
        // the draft artwork wired as their texture URL.
        var ironPipe = OcTestIronPipe.create(context);
        var gate = OcTestGatePortal.create(context);

        // 玩家建造的地狱门：工地占位类型 + 建造配方（#7：20 铁锭 + 20 铁矿）。
        var gateSite = OcTestGateSiteBuilding.create(context);
        var buildGate = OcTestBuildGateRecipe.create(context);

        // The undead faction: an absolute enemy team of its own (hostile to every non undead
        // team, allied with itself), colored the dark purple the client keys hostile bodies on.
        var undead = OcTestUndeadTeam.create(context);

        // The hostile bodies: the night zombie (the cheap main force), the hellhound (the fast
        // one) and the demon (the slow heavyweight with the hellfire turret).
        var hellfire = OcTestHellfireBullet.create(context);
        var hellfireTurret = OcTestHellfireTurret.create(context);
        var clawSwipe = OcTestClawSwipeBullet.create(context);
        var clawTurret = OcTestZombieClawTurret.create(context);
        var zombie = OcTestZombieEntity.create(context);
        var demon = OcTestDemonEntity.create(context);
        var hellhound = OcTestHellhoundEntity.create(context);

        // The underworld weather: the hell dimension's burning sky.
        var inferno = OcTestInfernoWeather.create(context);

        // Every entry under its own key, the registry key contract — in the same insertion
        // order as before (the registry's LinkedHashMap backing keeps it meaningful). The
        // player, the warehouse and the goods pair are the engine's built-ins — already
        // registered under the same keys by init(), enriched in place above, so nothing is
        // put for them here.
        engine.registryOf(OcEngineApiItemTag.class).put(metalTag.getNameKey(), metalTag);
        engine.registryOf(OcEngineApiItemTag.class).put(rawTag.getNameKey(), rawTag);
        engine.registryOf(OcEngineApiRecipe.class).put(smeltIron.getNameKey(), smeltIron);
        engine.registryOf(OcEngineApiBuildRecipe.class)
                .put(buildWarehouse.getNameKey(), buildWarehouse);
        engine.registryOf(OcEngineApiBuildRecipe.class)
                .put(buildSmelter.getNameKey(), buildSmelter);
        engine.registryOf(OcEngineApiBuildRecipe.class)
                .put(buildArsenal.getNameKey(), buildArsenal);
        engine.registryOf(OcEngineApiBuildRecipe.class)
                .put(buildIronMine.getNameKey(), buildIronMine);
        engine.registryOf(OcEngineApiBuildRecipe.class)
                .put(buildTurretPost.getNameKey(), buildTurretPost);
        // The gate recipe joins the build family: without this put the recipe existed as an
        // object nobody could look up — no builder offered it and BUILD answered "not found".
        engine.registryOf(OcEngineApiBuildRecipe.class)
                .put(buildGate.getNameKey(), buildGate);
        engine.registryOf(OcEngineApiEntityRecipe.class).put(trainPlayer.getNameKey(), trainPlayer);
        engine.registryOf(OcEngineApiEntityRecipe.class)
                .put(trainEngineer.getNameKey(), trainEngineer);
        engine.registryOf(OcEngineApiEntityRecipe.class).put(trainSoldier.getNameKey(), trainSoldier);
        engine.registryOf(OcEngineApiEntityRecipe.class).put(trainTank.getNameKey(), trainTank);
        engine.registryOf(OcEngineApiEntityRecipe.class)
                .put(trainBaseTruck.getNameKey(), trainBaseTruck);
        engine.registryOf(OcEngineApiWeather.class).put(rain.getNameKey(), rain);
        engine.registryOf(OcEngineApiWeather.class).put(storm.getNameKey(), storm);
        engine.registryOf(OcEngineApiWeather.class).put(sun.getNameKey(), sun);
        engine.registryOf(OcEngineApiTileTag.class).put(landTag.getNameKey(), landTag);
        engine.registryOf(OcEngineApiTileTag.class).put(waterTag.getNameKey(), waterTag);
        engine.registryOf(OcEngineApiTileTag.class).put(buildableTag.getNameKey(), buildableTag);
        engine.registryOf(OcEngineApiTile.class).put(road.getNameKey(), road);
        engine.registryOf(OcEngineApiTile.class).put(grass.getNameKey(), grass);
        engine.registryOf(OcEngineApiTile.class).put(water.getNameKey(), water);
        engine.registryOf(OcEngineApiEntityTag.class).put(crewTag.getNameKey(), crewTag);
        engine.registryOf(OcEngineApiEntity.class).put(baseTruck.getNameKey(), baseTruck);
        engine.registryOf(OcEngineApiEntity.class).put(builderUnit.getNameKey(), builderUnit);
        engine.registryOf(OcEngineApiEntity.class).put(soldier.getNameKey(), soldier);
        engine.registryOf(OcEngineApiEntity.class).put(tank.getNameKey(), tank);
        engine.registryOf(OcEngineApiBuilding.class).put(turretPost.getNameKey(), turretPost);
        engine.registryOf(OcEngineApiBuilding.class).put(ironMine.getNameKey(), ironMine);
        engine.registryOf(OcEngineApiBuilding.class).put(gateSite.getNameKey(), gateSite);
        engine.registryOf(OcEngineApiBuilding.class).put(smelter.getNameKey(), smelter);
        engine.registryOf(OcEngineApiBuilding.class).put(arsenal.getNameKey(), arsenal);
        engine.registryOf(OcEngineApiTurret.class).put(cannonTurret.getNameKey(), cannonTurret);
        engine.registryOf(OcEngineApiTurret.class).put(postCannon.getNameKey(), postCannon);
        engine.registryOf(OcEngineApiTurret.class).put(tankCannon.getNameKey(), tankCannon);
        engine.registryOf(OcEngineApiTurret.class).put(sidearm.getNameKey(), sidearm);
        engine.registryOf(OcEngineApiTurret.class).put(clawTurret.getNameKey(), clawTurret);
        engine.registryOf(OcEngineApiBullet.class).put(cannonShell.getNameKey(), cannonShell);
        engine.registryOf(OcEngineApiBullet.class).put(tankShell.getNameKey(), tankShell);
        engine.registryOf(OcEngineApiBullet.class).put(sidearmShell.getNameKey(), sidearmShell);
        engine.registryOf(OcEngineApiBullet.class).put(clawSwipe.getNameKey(), clawSwipe);
        engine.registryOf(io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBullet.class)
                .put(laserDefense.getNameKey(), laserDefense);
        engine.registryOf(OcEngineApiPipe.class).put(ironPipe.getNameKey(), ironPipe);
        engine.registryOf(OcEngineApiPortal.class).put(gate.getNameKey(), gate);
        engine.registryOf(OcEngineApiTeam.class).put(playerFaction.getNameKey(), playerFaction);
        engine.registryOf(OcEngineApiTeam.class).put(undead.getNameKey(), undead);
        engine.registryOf(OcEngineApiEntity.class).put(zombie.getNameKey(), zombie);
        engine.registryOf(OcEngineApiEntity.class).put(demon.getNameKey(), demon);
        engine.registryOf(OcEngineApiEntity.class).put(hellhound.getNameKey(), hellhound);
        engine.registryOf(OcEngineApiTurret.class).put(hellfireTurret.getNameKey(), hellfireTurret);
        engine.registryOf(OcEngineApiBullet.class).put(hellfire.getNameKey(), hellfire);
        engine.registryOf(OcEngineApiWeather.class).put(inferno.getNameKey(), inferno);

        // The zh-CN and en-US language packs for every key above plus the oc.engine.* built-ins.
        registerLanguagePacks(engine);

        // The surface noise tiles carry the plugin's surface semantics from now on (see
        // enrichNoiseTiles): the surface dimension already exists here (init() built it).
        enrichNoiseTiles(engine.dimensions().get(0), landTag, waterTag, buildableTag);
    }

    // Stamps the plugin's tile surface semantics onto a dimension's noise generator tile types,
    // in place. The build order ground check matches tags by name against the generator's six
    // internal tiles, which carry none until this stamps them: land on every walkable band,
    // buildable on the grass band, water naming the blocked surface (the hell dimension's lava
    // is the same water tile under the palette recolor). The generator owns one shared tile type
    // object per band, so one stamp per dimension covers every chunk it generates, and the
    // class level @Getter exposes the types without loading any chunk.
    private static void enrichNoiseTiles(@NonNull OcEngineDimension dimension,
            @NonNull OcEngineApiTileTag landTag, @NonNull OcEngineApiTileTag waterTag,
            @NonNull OcEngineApiTileTag buildableTag) {
        var generator = dimension.getGenerator();
        generator.getGrass().getTags().add(landTag);
        generator.getGrass().getTags().add(buildableTag);
        generator.getSand().getTags().add(landTag);
        generator.getForest().getTags().add(landTag);
        generator.getHill().getTags().add(landTag);
        generator.getWater().getTags().add(waterTag);
    }

    // The second map: the hell dimension under its own "hell" map, so the engine's flattened
    // dimension list reads surface = 0, hell = 1. The dimension reuses the registered inferno
    // weather as its sky and derives its noise generator seed from the world seed through a
    // named deterministic stream, so the underworld terrain is replayable from the world seed
    // alone. Determinism: creation times stay zero like every other content entry.
    public static void registerHellWorld(@NonNull OcEngine engine) {
        var inferno = (OcEngineWeather) engine.registryOf(OcEngineApiWeather.class)
                .get(INFERNO_WEATHER_KEY);
        long hellSeed = OcEngineDeterministicRandom
                .forStream(engine.getSeed(), "hell-generator").nextLong();
        var hellDimension = new OcEngineDimension(HELL_DIMENSION_NAME,
                "The burning underworld beneath the surface.", 0L, inferno,
                new OcEngineNoiseChunkGenerator(hellSeed));
        // The underworld terrain answers to the same surface semantics: land/buildable stamps
        // from the registry the content pass filled, so a hell-side warehouse or portal site
        // resolves its ground tags exactly like on the surface.
        enrichNoiseTiles(hellDimension,
                engine.registryOf(OcEngineApiTileTag.class).get(LAND_TILE_TAG_KEY),
                engine.registryOf(OcEngineApiTileTag.class).get(WATER_TILE_TAG_KEY),
                engine.registryOf(OcEngineApiTileTag.class).get(BUILDABLE_TILE_TAG_KEY));
        var hellMap = new OcEngineMap(HELL_MAP_NAME, "The underworld.", 0L);
        hellMap.getDimensions().add(hellDimension);
        engine.getMaps().add(hellMap);
    }

}
