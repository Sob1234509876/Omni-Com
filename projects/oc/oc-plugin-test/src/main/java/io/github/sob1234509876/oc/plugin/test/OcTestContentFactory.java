package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineLanguagePack;
import io.github.sob1234509876.oc.engine.OcEngineMap;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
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
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiTeam;
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiAbsoluteEnemyTeam;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiBullet;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurret;
import io.github.sob1234509876.oc.engine.sim.OcEngineDeterministicRandom;
import io.github.sob1234509876.oc.engine.sim.OcEngineNoiseChunkGenerator;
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

import java.net.URL;
import java.util.Locale;
import java.util.ResourceBundle;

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

    // Classic registry keys. The player entity, the warehouse building and the ore/ingot goods
    // pair are the engine's built-in content, so these keys delegate to the engine constants —
    // the plugin enriches the built-in registry entries instead of replacing them. The short
    // NAME constants below are the texture asset names (the draft SVG paths), not identities.
    public static final String METAL_TAG_KEY = "oc.testplugin.item-tag.metal";
    public static final String RAW_TAG_KEY = "oc.testplugin.item-tag.raw";
    public static final String IRON_ORE_ITEM_KEY = OcEngine.IRON_ORE_ITEM_KEY;
    public static final String IRON_INGOT_ITEM_KEY = OcEngine.IRON_INGOT_ITEM_KEY;
    public static final String SMELT_IRON_RECIPE_KEY = "oc.testplugin.recipe.smelt-iron";
    public static final String PLAYER_ENTITY_KEY = OcEngine.PLAYER_ENTITY_KEY;
    public static final String PLAYER_TEAM_KEY = OcPlayerFactionTeam.FACTION_NAME;
    public static final String WAREHOUSE_BUILDING_KEY = OcEngine.WAREHOUSE_BUILDING_KEY;
    public static final String BUILD_WAREHOUSE_RECIPE_KEY = "oc.testplugin.build-recipe.build-warehouse";
    public static final String BUILD_SMELTER_RECIPE_KEY = "oc.testplugin.build-recipe.build-smelter";
    public static final String BUILD_IRON_MINE_RECIPE_KEY = "oc.testplugin.build-recipe.build-iron-mine";
    public static final String BUILD_TURRET_POST_RECIPE_KEY = "oc.testplugin.build-recipe.build-turret-post";
    public static final String GATE_SITE_BUILDING_KEY = "oc.testplugin.building.gate-site";
    public static final String BUILD_GATE_RECIPE_KEY = "oc.testplugin.build-recipe.build-gate";
    public static final String TRAIN_SOLDIER_RECIPE_KEY = "oc.testplugin.entity-recipe.train-soldier";
    public static final String TRAIN_PLAYER_RECIPE_KEY = "oc.testplugin.entity-recipe.train-player";
    public static final String TRAIN_ENGINEER_RECIPE_KEY = "oc.testplugin.entity-recipe.train-engineer";
    public static final String TRAIN_TANK_RECIPE_KEY = "oc.testplugin.entity-recipe.train-tank";
    public static final String RECYCLE_ACTION_KEY = "oc.testplugin.action.recycle";
    public static final String RAIN_WEATHER_KEY = "oc.testplugin.weather.rain";
    public static final String SUN_WEATHER_KEY = "oc.testplugin.weather.sun";

    // Extension registry keys.
    public static final String ROAD_TILE_KEY = "oc.testplugin.tile.road";
    public static final String GRASS_TILE_KEY = "oc.testplugin.tile.grass";
    public static final String WATER_TILE_KEY = "oc.testplugin.tile.water";
    public static final String LAND_TILE_TAG_KEY = "oc.testplugin.tile-tag.land";
    public static final String WATER_TILE_TAG_KEY = "oc.testplugin.tile-tag.water";
    public static final String BUILDABLE_TILE_TAG_KEY = "oc.testplugin.tile-tag.buildable";
    public static final String CREW_TAG_KEY = "oc.testplugin.entity-tag.crew";
    public static final String BASE_TRUCK_ENTITY_KEY = "oc.testplugin.entity.base-truck";
    public static final String BUILDER_UNIT_ENTITY_KEY = "oc.testplugin.entity.builder-unit";
    public static final String SOLDIER_ENTITY_KEY = "oc.testplugin.entity.soldier";
    public static final String TANK_ENTITY_KEY = "oc.testplugin.entity.tank";
    public static final String TURRET_POST_BUILDING_KEY = "oc.testplugin.building.turret-post";
    public static final String IRON_MINE_BUILDING_KEY = "oc.testplugin.building.iron-mine";
    public static final String SMELTER_BUILDING_KEY = "oc.testplugin.building.smelter";
    public static final String CANNON_TURRET_KEY = "oc.testplugin.turret.cannon-turret";
    public static final String CANNON_SHELL_BULLET_KEY = "oc.testplugin.bullet.cannon-shell";
    public static final String TANK_CANNON_TURRET_KEY = "oc.testplugin.turret.tank-cannon";
    public static final String TANK_SHELL_BULLET_KEY = "oc.testplugin.bullet.tank-shell";
    public static final String SIDEARM_SHELL_BULLET_KEY = "oc.testplugin.bullet.sidearm-shell";
    public static final String PLAYER_SIDEARM_TURRET_KEY = "oc.testplugin.turret.player-sidearm";
    public static final String CLAW_SWIPE_BULLET_KEY = "oc.testplugin.bullet.claw-swipe";
    public static final String ZOMBIE_CLAW_TURRET_KEY = "oc.testplugin.turret.zombie-claws";
    public static final String LASER_DEFENSE_ANTIBULLET_KEY = "oc.testplugin.anti-bullet.laser-defense";
    public static final String IRON_PIPE_KEY = "oc.testplugin.pipe.iron-pipe";
    public static final String GATE_PORTAL_KEY = "oc.testplugin.portal.gate";
    public static final String STORM_WEATHER_KEY = "oc.testplugin.weather.storm";

    // Hostile life registry keys: the undead faction and its three soldier bodies, the demon's
    // fire hurler pair and the underworld weather.
    public static final String UNDEAD_TEAM_KEY = "oc.testplugin.team.undead";
    public static final String ZOMBIE_ENTITY_KEY = "oc.testplugin.entity.zombie";
    public static final String DEMON_ENTITY_KEY = "oc.testplugin.entity.demon";
    public static final String HELLHOUND_ENTITY_KEY = "oc.testplugin.entity.hellhound";
    public static final String HELLFIRE_TURRET_KEY = "oc.testplugin.turret.hellfire-turret";
    public static final String HELLFIRE_BULLET_KEY = "oc.testplugin.bullet.hellfire";
    public static final String INFERNO_WEATHER_KEY = "oc.testplugin.weather.inferno";

    // The underworld registry keys: the second map the plugin hangs its hell dimension on. The
    // names live on the engine (the server's palette logic keys on them), so they delegate.
    public static final String HELL_MAP_NAME = OcEngine.HELL_MAP_NAME;
    public static final String HELL_DIMENSION_NAME = OcEngine.HELL_DIMENSION_NAME;

    // The texture asset names (the readable short form the draft SVGs are filed under), kept
    // apart from the registry keys above — identity is the key, the file name stays short.
    public static final String IRON_ORE_ITEM_NAME = OcEngine.IRON_ORE_ITEM_NAME;
    public static final String IRON_INGOT_ITEM_NAME = OcEngine.IRON_INGOT_ITEM_NAME;
    public static final String PLAYER_ENTITY_NAME = OcEngine.PLAYER_ENTITY_NAME;
    public static final String WAREHOUSE_BUILDING_NAME = OcEngine.WAREHOUSE_BUILDING_NAME;
    public static final String ROAD_TILE_NAME = "road";
    public static final String GRASS_TILE_NAME = "grass";
    public static final String WATER_TILE_NAME = "water";
    public static final String BASE_TRUCK_ENTITY_NAME = "base-truck";
    public static final String BUILDER_UNIT_ENTITY_NAME = "builder-unit";
    public static final String SOLDIER_ENTITY_NAME = "soldier";
    public static final String IRON_MINE_BUILDING_NAME = "iron-mine";
    public static final String SMELTER_BUILDING_NAME = "smelter";
    public static final String CANNON_SHELL_BULLET_NAME = "cannon-shell";
    public static final String TANK_SHELL_BULLET_NAME = "tank-shell";
    public static final String SIDEARM_SHELL_BULLET_NAME = "sidearm-shell";
    public static final String CLAW_SWIPE_BULLET_NAME = "claw-swipe";
    public static final String LASER_DEFENSE_ANTIBULLET_NAME = "laser-defense";
    public static final String IRON_PIPE_NAME = "iron-pipe";

    // The smelter's flat fill look (the plugin written single color render form).
    public static final String SMELTER_COLOR = "#8a4b20";

    // The approved draft SVGs ride the plugin jar under /textures/<kind>/<name>.svg; the URL
    // only travels as data through the HasTexture and HasIcon fields — the consuming side
    // decides later what it renders from them. The asset names stay the readable short form.
    @NonNull
    private URL texture(@NonNull String kind, @NonNull String name) {
        URL url = OcTestContentFactory.class.getResource(
                "/textures/" + kind + "/" + name + ".svg");
        if (url == null) {
            throw new IllegalStateException(
                    "texture resource missing: /textures/" + kind + "/" + name + ".svg");
        }
        return url;
    }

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
        // The player faction: the plugin's own team for the living side (the absolute ally team
        // stays a template), hostile to the undead by key and allied with its own bodies.
        var playerFaction = new OcPlayerFactionTeam();

        // Item tags: the classic filter vocabulary.
        var metalTag = new OcEngineItemTag(METAL_TAG_KEY,
                "oc.testplugin.item-tag.metal.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
        var rawTag = new OcEngineItemTag(RAW_TAG_KEY,
                "oc.testplugin.item-tag.raw.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);

        // Items: the engine ships the ore/ingot pair as built-in starting goods, so the plugin
        // enriches those registry entries in place — the filter tags and the approved draft
        // icons — instead of replacing them with its own copies.
        var ironOre = (OcEngineItem) engine.registryOf(OcEngineApiItem.class)
                .get(IRON_ORE_ITEM_KEY);
        ironOre.getTags().add(metalTag);
        ironOre.getTags().add(rawTag);
        ironOre.setIcon(texture("items", IRON_ORE_ITEM_NAME));
        var ironIngot = (OcEngineItem) engine.registryOf(OcEngineApiItem.class)
                .get(IRON_INGOT_ITEM_KEY);
        ironIngot.getTags().add(metalTag);
        ironIngot.setIcon(texture("items", IRON_INGOT_ITEM_NAME));

        var smeltIron = new OcEngineRecipe(SMELT_IRON_RECIPE_KEY,
                "oc.testplugin.recipe.smelt-iron.description", 0L);
        smeltIron.getInput().add(OcEngineItemStack.of(ironOre, OcEngineAmounts.natural(2L)));
        smeltIron.getOutput().add(OcEngineItemStack.of(ironIngot, OcEngineAmounts.natural(1L)));

        // The player's sidearm: the weapon half of the ATTACK path — a modest marksman shell
        // whose flight budget (lifespan x speed) derives the 40 tile range the combat system
        // acquires targets with. Two hits drop the 50 health zombie body; the combat system
        // sweeps the flight segment per tick, so the fast shell also lands on the bodies a
        // chaser holds contact with.
        var sidearmShell = new OcEngineBullet(SIDEARM_SHELL_BULLET_KEY,
                "oc.testplugin.bullet.sidearm-shell.description", 0L);
        sidearmShell.setDamage(OcEngineAmounts.natural(25L));
        sidearmShell.setSpeed(5d);
        sidearmShell.setSplashDamage(OcEngineAmounts.ZERO);
        sidearmShell.setSplashRadius(0d);
        sidearmShell.setLifespan(8L);
        var sidearm = new OcEngineTurret(PLAYER_SIDEARM_TURRET_KEY,
                "oc.testplugin.turret.player-sidearm.description", 0L, sidearmShell);
        sidearm.setTicksPerAttack(5);
        sidearm.setRotationSpeed(1d / 10d); // 用户要求炮塔全速 1 秒转一圈（1/10 圈/tick）

        // The player: the engine's built-in body enriched into the classic engineer-fighter —
        // the plugin adds the draft art, the faction, one cargo bag, one construction arm (the
        // build path), one weapon (the sidearm, so ATTACK on a hostile lands damage) and one
        // skill (the recycle action, which the ACTION order path runs). The movement numbers
        // (speed, radius, health) stay the built-in's.
        var player = (OcEngineEntity) engine.registryOf(OcEngineApiEntity.class)
                .get(PLAYER_ENTITY_KEY);
        player.setTeam(playerFaction);
        player.setTexture(texture("entities", PLAYER_ENTITY_NAME));
        // #8 全体降速 1/3：玩家本体 1 → 1/3 瓦/tick，转向 1 → 1/3 圈/tick。
        player.setMaxSpeed(1d / 3d);
        player.setRotationSpeed(1d / 3d);
        // 加速度/减速度保持 1 不缩放，判断如下：期望速度 desired = min(maxSpeed, √(2·decel·dist))
        // 恒 ≤ maxSpeed，步长又夹到剩余距离，收敛性与 decel 的取值无关、不会发散；而 accel 与
        // decel 都 ≥ 任何类型的 maxSpeed（最大 4/9）， ramps 在一 tick 内饱和——与降速前
        // maxSpeed ≤ 1 时「一 tick 到全速」的形态完全一致。若同比缩到 1/3，行为逐 tick 相同
        // （仍一 tick 饱和），所以无需改动，保留默认值。
        var playerBag = new OcEngineInventory("oc.testplugin.inventory.player-bag",
                "oc.testplugin.inventory.player-bag.description", 0L);
        playerBag.setInputBus(true);
        playerBag.setOutputBus(true);
        playerBag.setSize(OcEngineAmounts.natural(1000L));
        player.getInventories().add(playerBag);
        var playerArm = new OcEngineBuilder("oc.testplugin.builder.builder-arm",
                "oc.testplugin.builder.builder-arm.description", 0L);
        playerArm.setSpeed(OcEngineAmounts.natural(5L));
        player.getBuilders().add(playerArm);
        player.getTurrets().add(sidearm);
        var recycle = new OcEngineAction(RECYCLE_ACTION_KEY,
                "oc.testplugin.action.recycle.description", 0L, recycleLogic);
        player.getActions().add(recycle);

        // The warehouse: the engine's built-in storage hall enriched with the draft art, the
        // assembly line that trains entities and the buildable ground constraint. The stock
        // floor (footprint, health, inventory) is already the built-in's.
        var warehouse = (OcEngineBuilding) engine.registryOf(OcEngineApiBuilding.class)
                .get(WAREHOUSE_BUILDING_KEY);
        warehouse.setTexture(texture("buildings", WAREHOUSE_BUILDING_NAME));
        var assembler = new OcEngineFactory("oc.testplugin.factory.warehouse-assembler",
                "oc.testplugin.factory.warehouse-assembler.description", 0L);
        assembler.setBatchSize(OcEngineAmounts.ONE);
        // speedMultiplier 是整数数量，1/3 不可表达：用户要求的工厂 ÷3 改走 tickStride=3
        // （每 3 tick 推进 1 批，精确 ÷3），倍率调用点保持 ONE。
        assembler.setSpeedMultiplier(OcEngineAmounts.ONE);
        assembler.setTickStride(3);
        warehouse.getFactories().add(assembler);
        // Tile surface semantics as content data: the warehouse wants buildable ground — the
        // engine's order progress system drops any of its build orders whose anchor tile
        // carries none of these tags.
        var landTag = new OcTestTileTag(LAND_TILE_TAG_KEY,
                "oc.testplugin.tile-tag.land.description", 0L, OcEngineTextures.DEFAULT_TEXTURE);
        var waterTag = new OcTestTileTag(WATER_TILE_TAG_KEY,
                "oc.testplugin.tile-tag.water.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
        var buildableTag = new OcTestTileTag(BUILDABLE_TILE_TAG_KEY,
                "oc.testplugin.tile-tag.buildable.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
        warehouse.getTilesCanBeOn().add(buildableTag);

        var buildWarehouse = new OcEngineBuildRecipe(BUILD_WAREHOUSE_RECIPE_KEY,
                "oc.testplugin.build-recipe.build-warehouse.description", 0L, warehouse);
        buildWarehouse.getInput()
                .add(OcEngineItemStack.of(ironOre, OcEngineAmounts.natural(2L)));

        // The TRAIN recipe slot: free training of one player unit, mounted on the warehouse
        // assembler — the recipe user contract that makes the assembly line offer it.
        var trainPlayer = new OcEngineEntityRecipe(TRAIN_PLAYER_RECIPE_KEY,
                "oc.testplugin.entity-recipe.train-player.description", 0L, player);
        trainPlayer.getRecipeUsers().add(assembler);

        // Weathers: the classic rain, the extension storm and the clear sky sun.
        var rain = new OcEngineWeather(RAIN_WEATHER_KEY,
                "oc.testplugin.weather.rain.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
        var storm = new OcEngineWeather(STORM_WEATHER_KEY,
                "oc.testplugin.weather.storm.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);
        var sun = new OcEngineWeather(SUN_WEATHER_KEY,
                "oc.testplugin.weather.sun.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);

        // The three content tiles: dirt road and grass carry the land tag, grass alone adds
        // the buildable one, and water stays off both (its water tag names it as the blocked
        // surface the engine passability already keys on through the tile key). The draft
        // artwork rides along as the texture URL on every tile.
        var road = new OcEngineTile(ROAD_TILE_KEY,
                "oc.testplugin.tile.road.description", 0L, "#8b6f47");
        road.getTags().add(landTag);
        road.setTexture(texture("tiles", ROAD_TILE_NAME));
        var grass = new OcEngineTile(GRASS_TILE_KEY,
                "oc.testplugin.tile.grass.description", 0L, "#7cb342");
        grass.getTags().add(landTag);
        grass.getTags().add(buildableTag);
        grass.setTexture(texture("tiles", GRASS_TILE_NAME));
        var water = new OcEngineTile(WATER_TILE_KEY,
                "oc.testplugin.tile.water.description", 0L, "#2196f3");
        water.getTags().add(waterTag);
        water.setTexture(texture("tiles", WATER_TILE_NAME));

        // The entity tag the carrier and portal filters match on.
        var crewTag = new OcEngineEntityTag(CREW_TAG_KEY,
                "oc.testplugin.entity-tag.crew.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);

        // The turret pairs: shared blueprints mounted on the soldier, the tank and the
        // turret post, registered under their keys.
        var cannonShell = new OcEngineBullet(CANNON_SHELL_BULLET_KEY,
                "oc.testplugin.bullet.cannon-shell.description", 0L);
        cannonShell.setDamage(OcEngineAmounts.natural(25L));
        cannonShell.setSpeed(5d);
        cannonShell.setPowerNeededToDestroy(OcEngineAmounts.natural(10L));
        cannonShell.setLifespan(100L);
        cannonShell.setTexture(texture("projectiles", CANNON_SHELL_BULLET_NAME));
        var cannonTurret = new OcEngineTurret(CANNON_TURRET_KEY,
                "oc.testplugin.turret.cannon-turret.description", 0L, cannonShell);
        cannonTurret.setTicksPerAttack(5);
        cannonTurret.setRotationSpeed(1d / 10d); // 用户要求炮塔全速 1 秒转一圈（1/10 圈/tick）
        // The turret barrel art of the turret post; the cannon turret is the type mounted there.
        cannonTurret.setTexture(texture("buildings", "turret-post-turret"));
        // The tank shell carries an area share around the impact: half the direct damage
        // splashes onto the strike target's camp within a two tile radius of the hit point,
        // falling off with the squared relative distance (engine splash semantics — the
        // shooter's enemies only).
        var tankShell = new OcEngineBullet(TANK_SHELL_BULLET_KEY,
                "oc.testplugin.bullet.tank-shell.description", 0L);
        tankShell.setDamage(OcEngineAmounts.natural(60L));
        tankShell.setSpeed(4d);
        tankShell.setSplashDamage(OcEngineAmounts.natural(2L));
        tankShell.setSplashRadius(2d);
        tankShell.setPowerNeededToDestroy(OcEngineAmounts.natural(20L));
        tankShell.setLifespan(120L);
        tankShell.setTexture(texture("projectiles", TANK_SHELL_BULLET_NAME));
        var tankCannon = new OcEngineTurret(TANK_CANNON_TURRET_KEY,
                "oc.testplugin.turret.tank-cannon.description", 0L, tankShell);
        tankCannon.setTicksPerAttack(10);
        tankCannon.setRotationSpeed(1d / 10d); // 用户要求炮塔全速 1 秒转一圈（1/10 圈/tick）
        tankCannon.setTexture(texture("entities", "tank-turret"));

        // The anti bullet battery: the Rust style laser defense — a close range battery that
        // burns incoming shells out of the sky.
        var laserDefense = new OcEngineAntiBullet(LASER_DEFENSE_ANTIBULLET_KEY,
                "oc.testplugin.anti-bullet.laser-defense.description", 0L);
        laserDefense.setRange(6d);
        laserDefense.setMaxPower(OcEngineAmounts.natural(50L));
        laserDefense.setPowerRegenerateRate(OcEngineAmounts.natural(5L));
        laserDefense.setTexture(texture("projectiles", LASER_DEFENSE_ANTIBULLET_NAME));

        // Movement speeds are tuned down to a third of the classic values: at one tile per tick
        // the bodies crossed the map faster than the client's interpolation could follow and the
        // night pressure overwhelmed the base before the player could react. Keep the relative
        // pace between the unit classes (hellhound > demon = truck > soldier > slow bodies).
        // The base truck: the supply vehicle with one carrier component whose white list
        // only accepts crew tagged entities (the HasFilter path), plus its own bag.
        var baseTruck = new OcEngineEntity(BASE_TRUCK_ENTITY_KEY,
                "oc.testplugin.entity.base-truck.description", 0L);
        baseTruck.setEntityType(EntityType.PASSIVE);
        baseTruck.setMaxSpeed(2d / 9d); // 用户要求全体降速 1/3（2/3 → 2/9）
        baseTruck.setRotationSpeed(1d / 3d); // 用户要求转向 ÷3
        baseTruck.setRadius(0.3d);
        baseTruck.setMaxHealth(OcEngineAmounts.natural(50L));
        baseTruck.setMaxShield(OcEngineAmounts.ZERO);
        baseTruck.setTeam(playerFaction);
        baseTruck.setTexture(texture("entities", BASE_TRUCK_ENTITY_NAME));
        baseTruck.getTags().add(crewTag);
        baseTruck.getTilesCanBeOn().add(landTag);
        var truckBed = new OcEngineCarrier("oc.testplugin.carrier.truck-bed",
                "oc.testplugin.carrier.truck-bed.description", 0L);
        truckBed.setMaxSize(OcEngineAmounts.natural(100L));
        truckBed.getEntityWhiteList().add(crewTag);
        baseTruck.getCarriers().add(truckBed);
        var truckBag = new OcEngineInventory("oc.testplugin.inventory.base-truck-bag",
                "oc.testplugin.inventory.base-truck-bag.description", 0L);
        truckBag.setInputBus(true);
        truckBag.setOutputBus(true);
        truckBag.setSize(OcEngineAmounts.natural(500L));
        baseTruck.getInventories().add(truckBag);

        // The builder unit: the entity side of the BUILD path.
        var builderUnit = new OcEngineEntity(BUILDER_UNIT_ENTITY_KEY,
                "oc.testplugin.entity.builder-unit.description", 0L);
        builderUnit.setEntityType(EntityType.PASSIVE);
        builderUnit.setMaxSpeed(1d / 9d); // 用户要求全体降速 1/3（1/3 → 1/9）
        builderUnit.setRotationSpeed(1d / 3d); // 用户要求转向 ÷3
        builderUnit.setRadius(0.3d);
        builderUnit.setMaxHealth(OcEngineAmounts.natural(50L));
        builderUnit.setMaxShield(OcEngineAmounts.ZERO);
        builderUnit.setTeam(playerFaction);
        builderUnit.setTexture(texture("entities", BUILDER_UNIT_ENTITY_NAME));
        var builderArm = new OcEngineBuilder("oc.testplugin.builder.builder-arm",
                "oc.testplugin.builder.builder-arm.description", 0L);
        builderArm.setSpeed(OcEngineAmounts.natural(5L));
        builderUnit.getBuilders().add(builderArm);
        var builderBag = new OcEngineInventory("oc.testplugin.inventory.builder-bag",
                "oc.testplugin.inventory.builder-bag.description", 0L);
        builderBag.setInputBus(true);
        builderBag.setOutputBus(true);
        builderBag.setSize(OcEngineAmounts.natural(200L));
        builderUnit.getInventories().add(builderBag);

        // The engineer's TRAIN recipe: five ore batches train one builder unit — the missing
        // production path the warehouse assembler mounts, so the storage hall trains engineers
        // the same way it trains players.
        var trainEngineer = new OcEngineEntityRecipe(TRAIN_ENGINEER_RECIPE_KEY,
                "oc.testplugin.entity-recipe.train-engineer.description", 0L, builderUnit);
        trainEngineer.getInput()
                .add(OcEngineItemStack.of(ironOre, OcEngineAmounts.natural(5L)));
        trainEngineer.getRecipeUsers().add(assembler);

        // The soldier: the combat path carrier on the player faction, animated through the
        // plugin's script render.
        var soldier = new OcEngineEntity(SOLDIER_ENTITY_KEY,
                "oc.testplugin.entity.soldier.description", 0L);
        soldier.setEntityType(EntityType.SOLDIER);
        soldier.setMaxSpeed(1d / 3d); // 用户要求全体降速 1/3（1 → 1/3）
        soldier.setRotationSpeed(1d / 3d); // 用户要求转向 ÷3
        soldier.setRadius(0.3d);
        soldier.setMaxHealth(OcEngineAmounts.natural(200L));
        soldier.setMaxShield(OcEngineAmounts.ZERO);
        soldier.setTeam(playerFaction);
        soldier.setTexture(texture("entities", SOLDIER_ENTITY_NAME));
        soldier.getTurrets().add(cannonTurret);
        soldier.setRender(OcTestAnimatedRender.getInstance());

        // The tank: the heavy combat unit rendered by the plugin's own render form — hull
        // and turret sprites, with a set-environment command swinging the turret layer to
        // the rotation the combat system writes on the turret instance. The hull art rides
        // the entity texture, the turret art the tank cannon's.
        var tank = new OcEngineEntity(TANK_ENTITY_KEY,
                "oc.testplugin.entity.tank.description", 0L);
        tank.setEntityType(EntityType.SOLDIER);
        tank.setMaxSpeed(1d / 9d); // 用户要求全体降速 1/3（1/3 → 1/9）
        tank.setRotationSpeed(1d / 20d); // 用户要求车体全速 2 秒转一圈（1/20 圈/tick）
        tank.setRadius(0.5d);
        tank.setMaxHealth(OcEngineAmounts.natural(500L));
        tank.setMaxShield(OcEngineAmounts.ZERO);
        tank.setTeam(playerFaction);
        tank.setTexture(texture("entities", "tank-hull"));
        tank.getTurrets().add(tankCannon);
        tank.setRender(OcTestTankRender.getInstance());

        // Every player-faction body counts as crew: the gate portal's whitelist admits exactly
        // these, so every unit the player commands can cross while the undead stay locked out
        // on both sides of the pair. (Previously only the base truck carried the tag, which
        // locked the player's own units out of hell.)
        for (var crewBody : new OcEngineEntity[]{player, builderUnit, soldier, tank}) {
            crewBody.getTags().add(crewTag);
        }

        // The turret post: the building side of the turret and anti bullet paths. The base
        // art rides the building texture, the barrel art the mounted cannon turret's.
        var turretPost = new OcEngineBuilding(TURRET_POST_BUILDING_KEY,
                "oc.testplugin.building.turret-post.description", 0L);
        turretPost.setMaxHealth(OcEngineAmounts.natural(300L));
        turretPost.setTexture(texture("buildings", "turret-post-base"));
        turretPost.getTurrets().add(cannonTurret);
        turretPost.getAntiBullet().add(laserDefense);

        // The iron mine: a one by one hole in the ground with its own stock floor. The
        // auto production is not content data but the plugin's iron mine task (submitted in
        // onRegister), which feeds the first non full inventory one ore per sweep.
        var ironMine = new OcEngineBuilding(IRON_MINE_BUILDING_KEY,
                "oc.testplugin.building.iron-mine.description", 0L);
        ironMine.setMaxHealth(OcEngineAmounts.natural(200L));
        ironMine.setTexture(texture("buildings", IRON_MINE_BUILDING_NAME));
        var mineStock = new OcEngineInventory("oc.testplugin.inventory.mine-stock",
                "oc.testplugin.inventory.mine-stock.description", 0L);
        mineStock.setInputBus(true);
        mineStock.setOutputBus(true);
        mineStock.setSize(OcEngineAmounts.natural(500L));
        ironMine.getInventories().add(mineStock);

        // The smelter: the production path on a building, rendered flat colored, and the
        // recipe user the smelt-iron recipe hangs on.
        var smelter = new OcEngineBuilding(SMELTER_BUILDING_KEY,
                "oc.testplugin.building.smelter.description", 0L);
        smelter.setWidth(2);
        smelter.setHeight(2);
        smelter.setMaxHealth(OcEngineAmounts.natural(400L));
        var smelterStock = new OcEngineInventory("oc.testplugin.inventory.smelter-stock",
                "oc.testplugin.inventory.smelter-stock.description", 0L);
        smelterStock.setInputBus(true);
        smelterStock.setOutputBus(true);
        smelterStock.setSize(OcEngineAmounts.natural(500L));
        smelter.getInventories().add(smelterStock);
        var smelterAssembler = new OcEngineFactory("oc.testplugin.factory.smelter-assembler",
                "oc.testplugin.factory.smelter-assembler.description", 0L);
        smelterAssembler.setBatchSize(OcEngineAmounts.ONE);
        // 同上：工厂 ÷3 走 tickStride=3。
        smelterAssembler.setSpeedMultiplier(OcEngineAmounts.ONE);
        smelterAssembler.setTickStride(3);
        smelter.getFactories().add(smelterAssembler);
        smelter.setTexture(texture("buildings", SMELTER_BUILDING_NAME));
        smelter.setRender(OcTestSingleColorRender.of(SMELTER_COLOR));
        // The smelter sits on buildable ground like the warehouse — the build order ground
        // check drops anchor tiles that carry none of these tags.
        smelter.getTilesCanBeOn().add(buildableTag);
        smeltIron.getRecipeUsers().add(smelterAssembler);

        // The tank's TRAIN recipe: ten ingots assemble one tank — the smelter assembler mounts
        // it, so the heavy metal work (smelting and tank assembly) stays on the smelter while
        // the warehouse trains the softer bodies.
        var trainTank = new OcEngineEntityRecipe(TRAIN_TANK_RECIPE_KEY,
                "oc.testplugin.entity-recipe.train-tank.description", 0L, tank);
        trainTank.getInput()
                .add(OcEngineItemStack.of(ironIngot, OcEngineAmounts.natural(10L)));
        trainTank.getRecipeUsers().add(smelterAssembler);

        // The soldier's TRAIN recipe: three ingots arm one soldier, mounted on the smelter
        // assembler next to the tank so an army assembles where the metal is smelted.
        var trainSoldier = new OcEngineEntityRecipe(TRAIN_SOLDIER_RECIPE_KEY,
                "oc.testplugin.entity-recipe.train-soldier.description", 0L, soldier);
        trainSoldier.getInput()
                .add(OcEngineItemStack.of(ironIngot, OcEngineAmounts.natural(3L)));
        trainSoldier.getRecipeUsers().add(smelterAssembler);

        // The iron mine's and the turret post's BUILD recipes: two ingots sink a mine (the ore
        // source of the whole economy), ten ingots raise a turret post (the fortress's gun). The
        // mine is paid in ingots on purpose — ore only comes out of mines, so a mine priced in
        // ore would lock the economy for good the moment the opening ore ran out.
        var buildIronMine = new OcEngineBuildRecipe(BUILD_IRON_MINE_RECIPE_KEY,
                "oc.testplugin.build-recipe.build-iron-mine.description", 0L, ironMine);
        buildIronMine.getInput()
                .add(OcEngineItemStack.of(ironIngot, OcEngineAmounts.natural(2L)));
        var buildTurretPost = new OcEngineBuildRecipe(BUILD_TURRET_POST_RECIPE_KEY,
                "oc.testplugin.build-recipe.build-turret-post.description", 0L, turretPost);
        buildTurretPost.getInput()
                .add(OcEngineItemStack.of(ironIngot, OcEngineAmounts.natural(10L)));

        // The smelter's BUILD recipe: ten ore raise one smelter — the engineer's construction
        // menu grows past the warehouse. The build recipes' users are the builder arms: both
        // the player's construction arm and the builder unit's arm raise both buildings.
        var buildSmelter = new OcEngineBuildRecipe(BUILD_SMELTER_RECIPE_KEY,
                "oc.testplugin.build-recipe.build-smelter.description", 0L, smelter);
        buildSmelter.getInput()
                .add(OcEngineItemStack.of(ironOre, OcEngineAmounts.natural(10L)));
        buildWarehouse.getRecipeUsers().add(playerArm);
        buildWarehouse.getRecipeUsers().add(builderArm);
        buildSmelter.getRecipeUsers().add(playerArm);
        buildSmelter.getRecipeUsers().add(builderArm);
        for (var arm : new OcEngineBuilder[]{playerArm, builderArm}) {
            buildIronMine.getRecipeUsers().add(arm);
            buildTurretPost.getRecipeUsers().add(arm);
        }

        // The logistic pair: pipe flow budget and the portal with a crew filter, both with
        // the draft artwork wired as their texture URL.
        var ironPipe = new OcEnginePipe(IRON_PIPE_KEY,
                "oc.testplugin.pipe.iron-pipe.description", 0L);
        ironPipe.setMaxFlow(OcEngineAmounts.natural(10L));
        ironPipe.setFlowRegenerationRate(OcEngineAmounts.natural(3L));
        ironPipe.setTexture(texture("projectiles", IRON_PIPE_NAME));
        var gate = new OcEnginePortal(GATE_PORTAL_KEY,
                "oc.testplugin.portal.gate.description", 0L);
        gate.setMaxFlow(OcEngineAmounts.natural(20L));
        gate.setFlowRegenerationRate(OcEngineAmounts.natural(1L));
        gate.setRate(10);
        gate.setTexture(texture("projectiles", "gate-portal"));
        gate.getEntityWhiteList().add(crewTag);

        // 玩家建造的地狱门：工地占位类型（tilesCanBeOn 与其他建筑同款 buildable）+ 建造
        // 配方（#7：20 铁锭 + 20 铁矿）。portalSite/portalType 让 advanceBuild 的完工分支
        // 拆掉工地占位、改为 spawnPortal 放门（未配对 → 与最旧未配对门 FIFO 配对）。
        // OcEngineBuildRecipe 的 output 槽位需要一个 building 类型——工地占位就是那个取舍：
        // 门本体是 portal 实例不是建筑，没有占位类型配方构造器无法成立。
        // 足迹 2x2 = 门本体的占地（OcEngineInstances 的传送门足迹，锚点在左上角）：工地
        // 必须把门将占据的四格全部预留住，否则邻格的建筑会让完工时的传送门落点检查
        // 拒绝放门（门落点四格必须全空且可通行）。
        var gateSite = new OcEngineBuilding(GATE_SITE_BUILDING_KEY,
                "oc.testplugin.building.gate-site.description", 0L);
        gateSite.setWidth(OcEngineInstances.PORTAL_FOOTPRINT);
        gateSite.setHeight(OcEngineInstances.PORTAL_FOOTPRINT);
        gateSite.setMaxHealth(OcEngineAmounts.natural(200L));
        gateSite.getTilesCanBeOn().add(buildableTag);
        gateSite.setTexture(texture("projectiles", "gate-portal"));
        var buildGate = new OcEngineBuildRecipe(BUILD_GATE_RECIPE_KEY,
                "oc.testplugin.build-recipe.build-gate.description", 0L, gateSite);
        buildGate.getInput()
                .add(OcEngineItemStack.of(ironIngot, OcEngineAmounts.natural(20L)));
        buildGate.getInput()
                .add(OcEngineItemStack.of(ironOre, OcEngineAmounts.natural(20L)));
        buildGate.setPortalSite(true);
        buildGate.setPortalType(gate);
        buildGate.getRecipeUsers().add(playerArm);
        buildGate.getRecipeUsers().add(builderArm);

        // The undead faction: an absolute enemy team of its own (hostile to every non undead
        // team, allied with itself), colored the dark purple the client keys hostile bodies on.
        var undead = new OcEngineApiAbsoluteEnemyTeam(UNDEAD_TEAM_KEY,
                "oc.testplugin.team.undead.description");
        undead.setColor(0xff8a2be2);
        undead.setCreationTime(0L);

        // The hostile bodies: the night zombie (the cheap main force), the hellhound (the fast
        // one) and the demon (the slow heavyweight with the hellfire turret). All three are
        // SOLDIER bodies of the undead team; the zombie carries a melee claw pair (two tile
        // reach, one wound every second) and the demon the hellfire turret.
        var hellfire = new OcEngineBullet(HELLFIRE_BULLET_KEY,
                "oc.testplugin.bullet.hellfire.description", 0L);
        hellfire.setDamage(OcEngineAmounts.natural(40L));
        hellfire.setSpeed(6d);
        hellfire.setSplashRadius(0d);
        hellfire.setLifespan(80L);
        var hellfireTurret = new OcEngineTurret(HELLFIRE_TURRET_KEY,
                "oc.testplugin.turret.hellfire-turret.description", 0L, hellfire);
        hellfireTurret.setRotationSpeed(1d / 10d); // 用户要求炮塔全速 1 秒转一圈（1/10 圈/tick）
        // The zombie's claws: a melee reach of about two tiles (lifespan x speed minus the
        // terminal tick) and a five wound swing on a one second cooldown — twenty hits to fell
        // the 100 health player, so the night pressure hurts without erasing an inattentive
        // player outright.
        var clawSwipe = new OcEngineBullet(CLAW_SWIPE_BULLET_KEY,
                "oc.testplugin.bullet.claw-swipe.description", 0L);
        clawSwipe.setDamage(OcEngineAmounts.natural(5L));
        clawSwipe.setSpeed(1d);
        clawSwipe.setSplashDamage(OcEngineAmounts.ZERO);
        clawSwipe.setSplashRadius(0d);
        clawSwipe.setLifespan(3L);
        var clawTurret = new OcEngineTurret(ZOMBIE_CLAW_TURRET_KEY,
                "oc.testplugin.turret.zombie-claws.description", 0L, clawSwipe);
        clawTurret.setTicksPerAttack(20);
        clawTurret.setRotationSpeed(1d / 10d); // 用户要求炮塔全速 1 秒转一圈（1/10 圈/tick）
        var zombie = new OcEngineEntity(ZOMBIE_ENTITY_KEY,
                "oc.testplugin.entity.zombie.description", 0L);
        zombie.setEntityType(EntityType.SOLDIER);
        zombie.setMaxSpeed(1d / 9d); // 用户要求全体降速 1/3（1/3 → 1/9）
        zombie.setRotationSpeed(1d / 3d); // 用户要求转向 ÷3
        zombie.setRadius(0.3d);
        zombie.setMaxHealth(OcEngineAmounts.natural(50L));
        zombie.setMaxShield(OcEngineAmounts.ZERO);
        zombie.setTeam(undead);
        zombie.getTurrets().add(clawTurret);
        var demon = new OcEngineEntity(DEMON_ENTITY_KEY,
                "oc.testplugin.entity.demon.description", 0L);
        demon.setEntityType(EntityType.SOLDIER);
        demon.setMaxSpeed(2d / 9d); // 用户要求全体降速 1/3（2/3 → 2/9）
        demon.setRotationSpeed(1d / 3d); // 用户要求转向 ÷3
        demon.setRadius(0.5d);
        demon.setMaxHealth(OcEngineAmounts.natural(300L));
        demon.setMaxShield(OcEngineAmounts.ZERO);
        demon.getTurrets().add(hellfireTurret);
        demon.setTeam(undead);
        var hellhound = new OcEngineEntity(HELLHOUND_ENTITY_KEY,
                "oc.testplugin.entity.hellhound.description", 0L);
        hellhound.setEntityType(EntityType.SOLDIER);
        hellhound.setMaxSpeed(4d / 9d); // 用户要求全体降速 1/3（4/3 → 4/9）
        hellhound.setRotationSpeed(1d / 3d); // 用户要求转向 ÷3
        hellhound.setRadius(0.4d);
        hellhound.setMaxHealth(OcEngineAmounts.natural(80L));
        hellhound.setMaxShield(OcEngineAmounts.ZERO);
        hellhound.setTeam(undead);

        // The underworld weather: the hell dimension's burning sky.
        var inferno = new OcEngineWeather(INFERNO_WEATHER_KEY,
                "oc.testplugin.weather.inferno.description", 0L,
                OcEngineTextures.DEFAULT_TEXTURE);

        // Every entry under its own key, the registry key contract. The player, the warehouse
        // and the goods pair are the engine's built-ins — already registered under the same
        // keys by init(), enriched in place above, so nothing is put for them here.
        engine.registryOf(OcEngineApiItemTag.class).put(metalTag.getNameKey(), metalTag);
        engine.registryOf(OcEngineApiItemTag.class).put(rawTag.getNameKey(), rawTag);
        engine.registryOf(OcEngineApiRecipe.class).put(smeltIron.getNameKey(), smeltIron);
        engine.registryOf(OcEngineApiBuildRecipe.class)
                .put(buildWarehouse.getNameKey(), buildWarehouse);
        engine.registryOf(OcEngineApiBuildRecipe.class)
                .put(buildSmelter.getNameKey(), buildSmelter);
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
        engine.registryOf(OcEngineApiTurret.class).put(cannonTurret.getNameKey(), cannonTurret);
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
