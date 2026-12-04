package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemTag;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiWeather;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiBuildRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiEntityRecipe;
import io.github.sob1234509876.oc.engine.api.gt.production.OcEngineApiRecipe;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuildRecipe;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineEntityRecipe;
import io.github.sob1234509876.oc.engine.gt.team.OcEngineTeams;
import io.github.sob1234509876.oc.engine.sim.OcEngineNoiseChunkGenerator;
import io.github.sob1234509876.oc.server.service.OcServerContentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The default content set: exactly the promised registry entries, all deterministic, with the
 * avatar entity carrying one inventory component and the warehouse carrying inventory + factory.
 */
class OcServerContentServiceTest {

    @Test
    @DisplayName("默认内容集按契约登记：2 标签、2 物品、1 配方、1 实体、1 建筑、1 建筑配方、1 实体配方、1 天气")
    void registersThePromisedContentSet() {
        var engine = new OcEngine(42L);
        engine.init();
        var content = new OcServerContentService();
        content.registerDefaultContent(engine);

        var itemTags = engine.registryOf(OcEngineApiItemTag.class);
        assertEquals(2, itemTags.size());
        assertTrue(itemTags.containsKey("metal"));
        assertTrue(itemTags.containsKey("raw"));

        var items = engine.registryOf(OcEngineApiItem.class);
        assertEquals(2, items.size());
        assertTrue(items.containsKey("iron-ore"));
        assertTrue(items.containsKey("iron-ingot"));

        assertEquals(1, engine.registryOf(OcEngineApiRecipe.class).size());
        assertTrue(engine.registryOf(OcEngineApiRecipe.class).containsKey("smelt-iron"));

        var avatar = (OcEngineEntity) engine.registryOf(OcEngineApiEntity.class).get("avatar");
        assertNotNull(avatar);
        assertEquals(1, avatar.getInventories().size());
        assertEquals(0L, avatar.getCreationTime());
        assertEquals(OcEngineTeams.ALLY, avatar.getTeam(),
                "the avatar is the player's own unit: absolute ally");

        var warehouse = (io.github.sob1234509876.oc.engine.gt.OcEngineBuilding) engine.registryOf(OcEngineApiBuilding.class).get("warehouse");
        assertNotNull(warehouse);
        assertEquals(1, warehouse.getInventories().size());
        assertEquals(1, warehouse.getFactories().size());
        assertEquals(2, warehouse.getWidth());
        // The building type carries no team: every instance the build flow spawns starts neutral.
        assertEquals(OcEngineTeams.NEUTRAL,
                OcEngineInstances.instantiate(engine, warehouse).getTeam(),
                "a fresh warehouse instance must stand on the absolute neutral team");

        var buildRecipe = (OcEngineBuildRecipe) engine.registryOf(OcEngineApiBuildRecipe.class).get("build-warehouse");
        assertNotNull(buildRecipe);
        assertEquals("warehouse", buildRecipe.getOutput().getName());

        var entityRecipe = (OcEngineEntityRecipe) engine.registryOf(OcEngineApiEntityRecipe.class).get("train-avatar");
        assertNotNull(entityRecipe);
        assertEquals("avatar", entityRecipe.getUnit().getName());

        assertTrue(engine.registryOf(OcEngineApiWeather.class).containsKey("rain"));
        assertEquals(6, content.getTileTable().size());

        // The codec tile table must pin the generator's render colors exactly: a drift would make
        // an FTP-restored chunk render in different colors than the noise preview that wrote it.
        assertEquals(OcEngineNoiseChunkGenerator.WATER_COLOR, content.getTileTable().get(0).getColor());
        assertEquals(OcEngineNoiseChunkGenerator.SAND_COLOR, content.getTileTable().get(1).getColor());
        assertEquals(OcEngineNoiseChunkGenerator.GRASS_COLOR, content.getTileTable().get(2).getColor());
        assertEquals(OcEngineNoiseChunkGenerator.FOREST_COLOR, content.getTileTable().get(3).getColor());
        assertEquals(OcEngineNoiseChunkGenerator.HILL_COLOR, content.getTileTable().get(4).getColor());
        assertEquals(OcEngineNoiseChunkGenerator.ROCK_COLOR, content.getTileTable().get(5).getColor());
        assertTrue(content.getTileTable().stream().allMatch(tile -> tile.getTexture() == null),
                "tiles carry no texture by default; the flat color goes through the render");
    }

}
