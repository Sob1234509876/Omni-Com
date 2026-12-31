package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineLanguagePack;
import io.github.sob1234509876.oc.engine.OcEnginePlugin;
import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.OcEngineWeather;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemTag;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiWeather;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiEntityRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemTag;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineRecipe;
import io.github.sob1234509876.oc.engine.gt.team.OcEngineTeams;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import java.math.BigInteger;
import java.util.ListResourceBundle;

// The test content plugin: the former server default content set, now shipped the way production
// content ships — as an OcEnginePlugin the server loads through the plugin seam. It lives on the
// test classpath, so the plugin loading test can point a spec's jar at the test class directory
// (URLClassLoader accepts directory URLs) and every fixture can register the same content through
// the real plugin path. Every value is deterministic (creation time fixed at 0) so two test runs
// register identical content.
//
// Identity is key shaped: the built-in replacements register under the engine's own oc.engine.*
// keys (a same key put replaces the built-in type wholesale), the plugin's own content follows
// the oc.servertest.<kind>.<name> convention. The zh-CN pack is a programmatic ListResourceBundle
// (a legal ResourceBundle implementation) so the i18n surface has a second language to answer
// with in tests without shipping properties files for the test class directory.
public final class OcServerTestContent {

    public static final String PLUGIN_NAME = "oc-test-content";
    public static final String PLUGIN_CLASS = "io.github.sob1234509876.oc.server.OcServerTestContent$TestContentPlugin";

    // The replaced built-ins ride the engine's own keys; the plugin's own content the
    // oc.servertest prefix.
    public static final String PLAYER_ENTITY_KEY = OcEngine.PLAYER_ENTITY_KEY;
    public static final String WAREHOUSE_BUILDING_KEY = OcEngine.WAREHOUSE_BUILDING_KEY;
    public static final String HAULER_ENTITY_KEY = "oc.servertest.entity.hauler";
    public static final String PLAYER_RECIPE_KEY = "oc.servertest.entity-recipe.train-player";
    public static final String SMELT_IRON_RECIPE_KEY = "oc.servertest.recipe.smelt-iron";
    public static final String BUILD_WAREHOUSE_RECIPE_KEY = "oc.servertest.build-recipe.build-warehouse";

    private OcServerTestContent() {
    }

    // The plugin class the loader instantiates. A public static nested class with a no-arg
    // constructor — exactly the shape a real content jar ships.
    public static final class TestContentPlugin implements OcEnginePlugin {

        @Override
        public String getName() {
            return PLUGIN_NAME;
        }

        @Override
        public void onRegister(OcEngine engine) {
            var metalTag = new OcEngineItemTag("oc.servertest.item-tag.metal",
                    "oc.servertest.item-tag.metal.description", 0L, OcEngineTextures.DEFAULT_TEXTURE);
            var rawTag = new OcEngineItemTag("oc.servertest.item-tag.raw",
                    "oc.servertest.item-tag.raw.description", 0L, OcEngineTextures.DEFAULT_TEXTURE);

            var ironOre = new OcEngineItem(OcEngine.IRON_ORE_ITEM_KEY,
                    "oc.engine.item.iron-ore.description", 0L, OcEngineTextures.DEFAULT_TEXTURE);
            ironOre.getTags().add(metalTag);
            ironOre.getTags().add(rawTag);

            var ironIngot = new OcEngineItem(OcEngine.IRON_INGOT_ITEM_KEY,
                    "oc.engine.item.iron-ingot.description", 0L, OcEngineTextures.DEFAULT_TEXTURE);
            ironIngot.getTags().add(metalTag);

            var smeltIron = new OcEngineRecipe(SMELT_IRON_RECIPE_KEY,
                    "oc.servertest.recipe.smelt-iron.description", 0L);
            smeltIron.getInput().add(OcEngineItemStack.of(ironOre, OcGggBigIntegerNumber.of(BigInteger.valueOf(2L))));
            smeltIron.getOutput().add(OcEngineItemStack.of(ironIngot, OcGggBigIntegerNumber.of(BigInteger.ONE)));

            var player = new OcEngineEntity(PLAYER_ENTITY_KEY,
                    "oc.engine.entity.player.description", 0L);
            player.setMaxSpeed(2d);
            player.setRadius(0.3d);
            player.setMaxHealth(OcGggBigIntegerNumber.of(BigInteger.valueOf(100L)));
            player.setMaxShield(OcGggBigIntegerNumber.of(BigInteger.ZERO));
            player.setTeam(OcEngineTeams.ALLY);
            var playerBag = new OcEngineInventory("oc.servertest.inventory.player-bag",
                    "oc.servertest.inventory.player-bag.description", 0L);
            playerBag.setInputBus(true);
            playerBag.setOutputBus(true);
            playerBag.setSize(OcGggBigIntegerNumber.of(BigInteger.valueOf(1000L)));
            player.getInventories().add(playerBag);

            // The hauler: a plain non player entity with one inventory bag, so the persistence
            // tests can exercise entity documents that are not the avatar's (the avatar skip
            // must not eat every entity document).
            var hauler = new OcEngineEntity(HAULER_ENTITY_KEY,
                    "oc.servertest.entity.hauler.description", 0L);
            hauler.setMaxSpeed(1.5d);
            hauler.setRadius(0.4d);
            hauler.setMaxHealth(OcGggBigIntegerNumber.of(BigInteger.valueOf(60L)));
            hauler.setMaxShield(OcGggBigIntegerNumber.of(BigInteger.valueOf(20L)));
            var haulerBag = new OcEngineInventory("oc.servertest.inventory.hauler-bag",
                    "oc.servertest.inventory.hauler-bag.description", 0L);
            haulerBag.setInputBus(true);
            haulerBag.setOutputBus(true);
            haulerBag.setSize(OcGggBigIntegerNumber.of(BigInteger.valueOf(500L)));
            hauler.getInventories().add(haulerBag);

            var warehouse = new OcEngineBuilding(WAREHOUSE_BUILDING_KEY,
                    "oc.engine.building.warehouse.description", 0L);
            warehouse.setWidth(2);
            warehouse.setHeight(2);
            warehouse.setMaxHealth(OcGggBigIntegerNumber.of(BigInteger.valueOf(500L)));
            // This warehouse sets no team: a building type may carry one now, and instances inherit
            // it; without one the instance keeps the OcEngineBuildingInstance default (neutral).
            var warehouseStock = new OcEngineInventory("oc.engine.inventory.warehouse-stock",
                    "oc.engine.inventory.warehouse-stock.description", 0L);
            warehouseStock.setInputBus(true);
            warehouseStock.setOutputBus(true);
            warehouseStock.setSize(OcGggBigIntegerNumber.of(BigInteger.valueOf(10000L)));
            warehouse.getInventories().add(warehouseStock);
            var assembler = new OcEngineFactory("oc.servertest.factory.warehouse-assembler",
                    "oc.servertest.factory.warehouse-assembler.description", 0L);
            assembler.setBatchSize(OcGggBigIntegerNumber.of(BigInteger.ONE));
            assembler.setSpeedMultiplier(OcGggBigIntegerNumber.of(BigInteger.ONE));
            warehouse.getFactories().add(assembler);

            var buildWarehouse = new OcEngineBuildRecipe("oc.servertest.build-recipe.build-warehouse",
                    "oc.servertest.build-recipe.build-warehouse.description", 0L, warehouse);
            buildWarehouse.getInput().add(OcEngineItemStack.of(ironOre, OcGggBigIntegerNumber.of(BigInteger.valueOf(2L))));

            // The TRAIN recipe slot resolves entity recipes: free training (no inputs) of one player.
            var trainPlayer = new OcEngineEntityRecipe(PLAYER_RECIPE_KEY,
                    "oc.servertest.entity-recipe.train-player.description", 0L, player);

            var rain = new OcEngineWeather("oc.servertest.weather.rain",
                    "oc.servertest.weather.rain.description", 0L, OcEngineTextures.DEFAULT_TEXTURE);

            engine.registryOf(OcEngineApiItemTag.class).put(metalTag.getNameKey(), metalTag);
            engine.registryOf(OcEngineApiItemTag.class).put(rawTag.getNameKey(), rawTag);
            engine.registryOf(OcEngineApiItem.class).put(ironOre.getNameKey(), ironOre);
            engine.registryOf(OcEngineApiItem.class).put(ironIngot.getNameKey(), ironIngot);
            engine.registryOf(OcEngineApiRecipe.class).put(smeltIron.getNameKey(), smeltIron);
            engine.registryOf(OcEngineApiEntity.class).put(player.getNameKey(), player);
            engine.registryOf(OcEngineApiEntity.class).put(hauler.getNameKey(), hauler);
            engine.registryOf(OcEngineApiBuilding.class).put(warehouse.getNameKey(), warehouse);
            engine.registryOf(OcEngineApiBuildRecipe.class).put(buildWarehouse.getNameKey(), buildWarehouse);
            engine.registryOf(OcEngineApiEntityRecipe.class).put(trainPlayer.getNameKey(), trainPlayer);
            engine.registryOf(OcEngineApiWeather.class).put(rain.getNameKey(), rain);

            // The plugin's own zh-CN pack: overrides the engine's player text (later registration
            // wins) and adds the plugin's own keys, so the registry displayName resolution and the
            // i18n endpoint have real plugin-pack data to answer tests with.
            engine.i18nRegistry().register(new OcEngineLanguagePack("zh-CN", 0L,
                    new TestContentZhBundle()));
        }

    }

    // The plugin's zh-CN bundle: the two texts the content endpoint tests assert on, one
    // overriding an engine built-in key (the player display name) and one plugin private.
    public static final class TestContentZhBundle extends ListResourceBundle {

        public static final String PLAYER_DISPLAY_NAME = "测试玩家";
        public static final String SMELT_RECIPE_DISPLAY_NAME = "熔炼铁锭（测试）";

        @Override
        protected Object[][] getContents() {
            return new Object[][] {
                    {OcEngine.PLAYER_ENTITY_KEY, PLAYER_DISPLAY_NAME},
                    {PLAYER_RECIPE_KEY, SMELT_RECIPE_DISPLAY_NAME},
            };
        }

    }

}
