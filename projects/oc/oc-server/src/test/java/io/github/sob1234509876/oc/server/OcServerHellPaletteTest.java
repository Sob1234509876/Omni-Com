package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineMap;
import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.OcEngineWeather;
import io.github.sob1234509876.oc.engine.sim.OcEngineNoiseChunkGenerator;
import io.github.sob1234509876.oc.server.service.OcServerChunkView;
import io.github.sob1234509876.oc.server.service.OcServerTilePaletteService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

// The dimension aware tile palette: the hell dimension answers its chunk views with the
// underworld recolor (every tile: netherrack ground, charred woodland, lava water), the surface with the
// generator colors — names and codec indices stay shared, so the FTP archive is untouched.
// The palette table contract and the live chunk view path each get one @Test.
class OcServerHellPaletteTest {

    private static final String HELL_WATER = "#e25822";
    private static final String HELL_SAND = "#8a4a3a";
    private static final String HELL_GRASS = "#7a1f1f";
    private static final String HELL_FOREST = "#4a1414";
    private static final String HELL_HILL = "#5a3d3d";
    private static final String HELL_ROCK = "#2e2226";

    @Test
    @DisplayName("调色表契约：hell 表与 surface 表同名同序，六种地块全部换成地狱色")
    void hellTableKeepsNamesAndOrderButRecolorsEveryTile() {
        var palette = new OcServerTilePaletteService();

        var surface = palette.getTileTable();
        var hell = palette.tileTableFor(OcEngine.HELL_DIMENSION_NAME);
        assertEquals(surface.size(), hell.size(), "same tile count");
        assertEquals(palette.getTileNames(),
                hell.stream().map(tile -> tile.getNameKey()).toList(),
                "same names in codec index order");

        assertEquals(HELL_WATER, hell.get(0).getColor(), "water becomes lava orange");
        assertEquals(HELL_SAND, hell.get(1).getColor(), "sand becomes soul sand red");
        assertEquals(HELL_GRASS, hell.get(2).getColor(), "grass becomes netherrack dark red");
        assertEquals(HELL_FOREST, hell.get(3).getColor(), "forest becomes charred crimson");
        assertEquals(HELL_HILL, hell.get(4).getColor(), "hill becomes dark basalt");
        assertEquals(HELL_ROCK, hell.get(5).getColor(), "rock becomes blackened");
    }

    @Test
    @DisplayName("surface 表保持生成器颜色；未知维度名回落 surface 表")
    void surfaceTableStaysTheGeneratorColorsAndUnknownNamesFallBack() {
        var palette = new OcServerTilePaletteService();

        assertEquals(OcEngineNoiseChunkGenerator.WATER_COLOR, palette.getTileTable().get(0).getColor());
        assertEquals(OcEngineNoiseChunkGenerator.SAND_COLOR, palette.getTileTable().get(1).getColor());
        assertEquals(OcEngineNoiseChunkGenerator.GRASS_COLOR, palette.getTileTable().get(2).getColor());
        assertEquals(palette.getTileTable(), palette.tileTableFor("moon"),
                "an unknown dimension answers the surface table");
    }

    @Test
    @DisplayName("chunk view：hell 维度的 renders 换地狱配色，surface 维度保持原色")
    void chunkViewsCarryTheDimensionColors() {
        var fx = OcServerTestSupport.bareFixture();
        // Hang the hell dimension exactly the way the content plugin does: own map, own seed.
        var hell = new OcEngineDimension(OcEngine.HELL_DIMENSION_NAME,
                "The burning underworld beneath the surface.", 0L,
                new OcEngineWeather("inferno", "test weather", 0L,
                        OcEngineTextures.DEFAULT_TEXTURE),
                new OcEngineNoiseChunkGenerator(7L));
        var hellMap = new OcEngineMap(OcEngine.HELL_MAP_NAME, "The underworld.", 0L);
        hellMap.getDimensions().add(hell);
        fx.engine.getMaps().add(hellMap);
        // One tick so the chunk loading system pins chunk (0,0) of both dimensions: the views
        // then answer live instead of through the FTP stub (which stays unwired in the fixture).
        fx.engine.tick();

        OcServerChunkView surface = fx.engineService.chunkView(0L, 0L, 0L);
        OcServerChunkView hellView = fx.engineService.chunkView(1L, 0L, 0L);

        List<String> names = fx.tilePalette.getTileNames();
        int water = names.indexOf("water");
        int sand = names.indexOf("sand");
        int grass = names.indexOf("grass");

        assertEquals(OcEngineNoiseChunkGenerator.WATER_COLOR,
                surface.getRenders().get(water).getColor(), "surface water keeps its blue");
        assertEquals(OcEngineNoiseChunkGenerator.GRASS_COLOR,
                surface.getRenders().get(grass).getColor(), "surface grass keeps its green");

        assertEquals(HELL_WATER, hellView.getRenders().get(water).getColor(),
                "hell water renders lava orange");
        assertEquals(HELL_SAND, hellView.getRenders().get(sand).getColor(),
                "hell sand renders soul sand red");
        assertEquals(HELL_GRASS, hellView.getRenders().get(grass).getColor(),
                "hell grass renders netherrack dark red");
        assertEquals(HELL_FOREST, hellView.getRenders().get(names.indexOf("forest")).getColor(),
                "hell forest renders charred crimson, not the surface green");
        assertEquals(HELL_ROCK, hellView.getRenders().get(names.indexOf("rock")).getColor(),
                "hell rock renders blackened");
    }

}
