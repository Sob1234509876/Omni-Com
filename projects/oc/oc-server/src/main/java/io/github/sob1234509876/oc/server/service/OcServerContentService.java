package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.OcEngineTile;
import io.github.sob1234509876.oc.engine.OcEngineWeather;
import io.github.sob1234509876.oc.engine.sim.OcEngineNoiseChunkGenerator;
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
import io.github.sob1234509876.oc.engine.gt.team.OcEngineTeams;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineRecipe;
import io.github.sob1234509876.oc.googology.Natural;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Registers the minimal playable default content set into the engine registries after
 * {@code engine.init()}. Every value here is deterministic (creation time fixed at {@code 0}, no
 * random numbers anywhere) so two server runs register byte identical content and the persisted
 * tile/instance data stays meaningful across restarts. The names double as the registry keys the
 * command translation resolves ({@code recipeName} slots), so they are part of the server contract.
 */
@Slf4j
@Data
@NoArgsConstructor
@Service
public class OcServerContentService {

    public static final String AVATAR_ENTITY_NAME = "avatar";
    public static final String WAREHOUSE_BUILDING_NAME = "warehouse";
    public static final String AVATAR_RECIPE_NAME = "train-avatar";

    /**
     * The fixed tile index table of the chunk codec: the six noise tiles in generator field order,
     * with the generator's fixed render colors so an FTP-restored chunk renders exactly like the
     * noise preview that produced it.
     */
    @NonNull
    private final List<@NonNull OcEngineTile> tileTable = List.of(
            new OcEngineTile("water", "Deep water; impassable terrain.", 0L,
                    OcEngineNoiseChunkGenerator.WATER_COLOR),
            new OcEngineTile("sand", "Beach strip along the water line.", 0L,
                    OcEngineNoiseChunkGenerator.SAND_COLOR),
            new OcEngineTile("grass", "Open buildable grass land.", 0L,
                    OcEngineNoiseChunkGenerator.GRASS_COLOR),
            new OcEngineTile("forest", "Moist open land with trees.", 0L,
                    OcEngineNoiseChunkGenerator.FOREST_COLOR),
            new OcEngineTile("hill", "Raised walkable ground.", 0L,
                    OcEngineNoiseChunkGenerator.HILL_COLOR),
            new OcEngineTile("rock", "Impassable rock high ground.", 0L,
                    OcEngineNoiseChunkGenerator.ROCK_COLOR));

    /** The tile table as plain names, in codec index order; this is the client-facing palette. */
    @NonNull
    private final List<@NonNull String> tileNames = tileTable.stream().map(OcEngineTile::getName).toList();

    /**
     * The content set: two item tags ({@code metal}, {@code raw}), two items ({@code iron-ore},
     * {@code iron-ingot}), one recipe ({@code smelt-iron}), one building type ({@code warehouse}
     * with an inventory and a factory component), one build recipe ({@code build-warehouse}), one
     * entity recipe ({@code train-avatar}) and one weather ({@code rain}) — plus the {@code avatar}
     * entity type (one inventory component) every player's avatar instantiates from. Teams: the
     * avatar type is the {@link OcEngineTeams#ALLY
     * absolute ally} (it is the player's own unit and hostile to nobody), and the warehouse keeps
     * the {@link OcEngineTeams#NEUTRAL absolute neutral} that every fresh building instance starts
     * with (the build flow instantiates the type as is, so no override is needed). Six noise tiles
     * already live inside the engine's generator; this table only pins their index order.
     */
    public void registerDefaultContent(@NonNull OcEngine engine) {
        var metalTag = new OcEngineItemTag("metal", "Refined metal goods.", 0L, OcEngineTextures.DEFAULT_TEXTURE);
        var rawTag = new OcEngineItemTag("raw", "Unprocessed raw resources.", 0L, OcEngineTextures.DEFAULT_TEXTURE);

        var ironOre = new OcEngineItem("iron-ore", "Raw iron ore dug from the ground.", 0L, OcEngineTextures.DEFAULT_TEXTURE);
        ironOre.getTags().add(metalTag);
        ironOre.getTags().add(rawTag);

        var ironIngot = new OcEngineItem("iron-ingot", "A smelted bar of iron.", 0L, OcEngineTextures.DEFAULT_TEXTURE);
        ironIngot.getTags().add(metalTag);

        var smeltIron = new OcEngineRecipe("smelt-iron", "Two ore batches become one ingot.", 0L);
        smeltIron.getInput().add(OcEngineItemStack.of(ironOre, Natural.of(2L)));
        smeltIron.getOutput().add(OcEngineItemStack.of(ironIngot, Natural.of(1L)));

        var avatar = new OcEngineEntity(AVATAR_ENTITY_NAME, "The player's controllable avatar.", 0L);
        avatar.setMaxSpeed(2d);
        avatar.setRadius(0.3d);
        avatar.setMaxHealth(Natural.of(100L));
        avatar.setMaxShield(Natural.ZERO);
        avatar.setTeam(OcEngineTeams.ALLY);
        var avatarBag = new OcEngineInventory("avatar-bag", "Everything the avatar carries.", 0L);
        avatarBag.setInputBus(true);
        avatarBag.setOutputBus(true);
        avatarBag.setSize(Natural.of(1000L));
        avatar.getInventories().add(avatarBag);

        var warehouse = new OcEngineBuilding(WAREHOUSE_BUILDING_NAME, "A two by two storage and assembly hall.", 0L);
        warehouse.setWidth(2);
        warehouse.setHeight(2);
        warehouse.setMaxHealth(Natural.of(500L));
        // The building type carries no team of its own: the build flow instantiates it with the
        // OcEngineBuildingInstance default, which is the absolute neutral team.
        var warehouseStock = new OcEngineInventory("warehouse-stock", "The warehouse storage floor.", 0L);
        warehouseStock.setInputBus(true);
        warehouseStock.setOutputBus(true);
        warehouseStock.setSize(Natural.of(10000L));
        warehouse.getInventories().add(warehouseStock);
        var assembler = new OcEngineFactory("warehouse-assembler", "The warehouse assembly line.", 0L);
        assembler.setBatchSize(Natural.of(1L));
        assembler.setSpeedMultiplier(Natural.ONE);
        warehouse.getFactories().add(assembler);

        var buildWarehouse = new OcEngineBuildRecipe("build-warehouse", "Two ore raise one warehouse.", 0L, warehouse);
        buildWarehouse.getInput().add(OcEngineItemStack.of(ironOre, Natural.of(2L)));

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

        log.info("Registered the default content set (2 tags, 2 items, 1 recipe, 1 entity, 1 building, 1 build recipe, 1 entity recipe, 1 weather)");
    }

    /** The avatar entity type every player's avatar instantiates from. */
    @NonNull
    public OcEngineEntity avatarType(@NonNull OcEngine engine) {
        return (OcEngineEntity) engine.registryOf(OcEngineApiEntity.class)
                .get(AVATAR_ENTITY_NAME);
    }

    /** The training recipe that produces the avatar entity type (TRAIN's default content recipe). */
    @NonNull
    public OcEngineEntityRecipe avatarRecipe(@NonNull OcEngine engine) {
        return (OcEngineEntityRecipe) engine.registryOf(OcEngineApiEntityRecipe.class)
                .get(AVATAR_RECIPE_NAME);
    }

}
