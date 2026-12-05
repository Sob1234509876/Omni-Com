package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngine;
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

// The test content plugin: the former server default content set, now shipped the way production
// content ships — as an OcEnginePlugin the server loads through the plugin seam. It lives on the
// test classpath, so the plugin loading test can point a spec's jar at the test class directory
// (URLClassLoader accepts directory URLs) and every fixture can register the same content through
// the real plugin path. Every value is deterministic (creation time fixed at 0) so two test runs
// register identical content.
public final class OcServerTestContent {

    public static final String PLUGIN_NAME = "oc-test-content";
    public static final String PLUGIN_CLASS = "io.github.sob1234509876.oc.server.OcServerTestContent$TestContentPlugin";

    public static final String AVATAR_ENTITY_NAME = "avatar";
    public static final String WAREHOUSE_BUILDING_NAME = "warehouse";
    public static final String AVATAR_RECIPE_NAME = "train-avatar";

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
            var metalTag = new OcEngineItemTag("metal", "Refined metal goods.", 0L, OcEngineTextures.DEFAULT_TEXTURE);
            var rawTag = new OcEngineItemTag("raw", "Unprocessed raw resources.", 0L, OcEngineTextures.DEFAULT_TEXTURE);

            var ironOre = new OcEngineItem("iron-ore", "Raw iron ore dug from the ground.", 0L, OcEngineTextures.DEFAULT_TEXTURE);
            ironOre.getTags().add(metalTag);
            ironOre.getTags().add(rawTag);

            var ironIngot = new OcEngineItem("iron-ingot", "A smelted bar of iron.", 0L, OcEngineTextures.DEFAULT_TEXTURE);
            ironIngot.getTags().add(metalTag);

            var smeltIron = new OcEngineRecipe("smelt-iron", "Two ore batches become one ingot.", 0L);
            smeltIron.getInput().add(OcEngineItemStack.of(ironOre, OcGggBigIntegerNumber.of(BigInteger.valueOf(2L))));
            smeltIron.getOutput().add(OcEngineItemStack.of(ironIngot, OcGggBigIntegerNumber.of(BigInteger.ONE)));

            var avatar = new OcEngineEntity(AVATAR_ENTITY_NAME, "The player's controllable avatar.", 0L);
            avatar.setMaxSpeed(2d);
            avatar.setRadius(0.3d);
            avatar.setMaxHealth(OcGggBigIntegerNumber.of(BigInteger.valueOf(100L)));
            avatar.setMaxShield(OcGggBigIntegerNumber.of(BigInteger.ZERO));
            avatar.setTeam(OcEngineTeams.ALLY);
            var avatarBag = new OcEngineInventory("avatar-bag", "Everything the avatar carries.", 0L);
            avatarBag.setInputBus(true);
            avatarBag.setOutputBus(true);
            avatarBag.setSize(OcGggBigIntegerNumber.of(BigInteger.valueOf(1000L)));
            avatar.getInventories().add(avatarBag);

            var warehouse = new OcEngineBuilding(WAREHOUSE_BUILDING_NAME, "A two by two storage and assembly hall.", 0L);
            warehouse.setWidth(2);
            warehouse.setHeight(2);
            warehouse.setMaxHealth(OcGggBigIntegerNumber.of(BigInteger.valueOf(500L)));
            // The building type carries no team of its own: the build flow instantiates it with the
            // OcEngineBuildingInstance default, which is the absolute neutral team.
            var warehouseStock = new OcEngineInventory("warehouse-stock", "The warehouse storage floor.", 0L);
            warehouseStock.setInputBus(true);
            warehouseStock.setOutputBus(true);
            warehouseStock.setSize(OcGggBigIntegerNumber.of(BigInteger.valueOf(10000L)));
            warehouse.getInventories().add(warehouseStock);
            var assembler = new OcEngineFactory("warehouse-assembler", "The warehouse assembly line.", 0L);
            assembler.setBatchSize(OcGggBigIntegerNumber.of(BigInteger.ONE));
            assembler.setSpeedMultiplier(OcGggBigIntegerNumber.of(BigInteger.ONE));
            warehouse.getFactories().add(assembler);

            var buildWarehouse = new OcEngineBuildRecipe("build-warehouse", "Two ore raise one warehouse.", 0L, warehouse);
            buildWarehouse.getInput().add(OcEngineItemStack.of(ironOre, OcGggBigIntegerNumber.of(BigInteger.valueOf(2L))));

            // The TRAIN recipe slot resolves entity recipes: free training (no inputs) of one avatar.
            var trainAvatar = new OcEngineEntityRecipe(AVATAR_RECIPE_NAME, "Trains one avatar unit.", 0L, avatar);

            var rain = new OcEngineWeather("rain", "Rain wetens the land.", 0L, OcEngineTextures.DEFAULT_TEXTURE);

            engine.registryOf(OcEngineApiItemTag.class).put(metalTag.getName(), metalTag);
            engine.registryOf(OcEngineApiItemTag.class).put(rawTag.getName(), rawTag);
            engine.registryOf(OcEngineApiItem.class).put(ironOre.getName(), ironOre);
            engine.registryOf(OcEngineApiItem.class).put(ironIngot.getName(), ironIngot);
            engine.registryOf(OcEngineApiRecipe.class).put(smeltIron.getName(), smeltIron);
            engine.registryOf(OcEngineApiEntity.class).put(avatar.getName(), avatar);
            engine.registryOf(OcEngineApiBuilding.class).put(warehouse.getName(), warehouse);
            engine.registryOf(OcEngineApiBuildRecipe.class).put(buildWarehouse.getName(), buildWarehouse);
            engine.registryOf(OcEngineApiEntityRecipe.class).put(trainAvatar.getName(), trainAvatar);
            engine.registryOf(OcEngineApiWeather.class).put(rain.getName(), rain);
        }

    }

}
