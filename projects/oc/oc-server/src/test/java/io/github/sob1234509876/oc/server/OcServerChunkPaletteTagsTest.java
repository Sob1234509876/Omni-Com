package io.github.sob1234509876.oc.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineMap;
import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.OcEngineWeather;
import io.github.sob1234509876.oc.engine.gt.OcEngineTileTag;
import io.github.sob1234509876.oc.engine.sim.OcEngineNoiseChunkGenerator;
import io.github.sob1234509876.oc.server.service.OcServerChunkView;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The chunk view's paletteTags projection: one tile-tag name-key list per palette entry, in the
// codec order, read off the dimension's live generator tiles (the instances the content plugin
// stamps land/buildable/water onto). The surface and hell dimensions must both answer aligned
// tags, so a build preview's per-cell ground check matches the server's build gate.
class OcServerChunkPaletteTagsTest {

    private static final String BUILDABLE_TAG_KEY = "oc.servertest.tile-tag.buildable";

    @Test
    @DisplayName("chunk view paletteTags：surface 与 hell 都与 palette 一一对应，grass 带 buildable 标签")
    void liveChunkViewsCarryAlignedPaletteTagsOnBothDimensions() {
        var fx = OcServerTestSupport.fixture();
        var buildable = buildableTag();
        var surface = fx.engine.dimensions().get(0);
        surface.getGenerator().getGrass().getTags().add(buildable);
        // Hang the hell dimension the way production content does: own map, own generator. The
        // tags are stamped per dimension's generator instance, exactly like enrichNoiseTiles does
        // for both worlds.
        var hell = new OcEngineDimension(OcEngine.HELL_DIMENSION_NAME,
                "The burning underworld beneath the surface.", 0L,
                new OcEngineWeather("inferno", "test weather", 0L,
                        OcEngineTextures.DEFAULT_TEXTURE),
                new OcEngineNoiseChunkGenerator(7L));
        hell.getGenerator().getGrass().getTags().add(buildable);
        var hellMap = new OcEngineMap(OcEngine.HELL_MAP_NAME, "The underworld.", 0L);
        hellMap.getDimensions().add(hell);
        fx.engine.getMaps().add(hellMap);
        // Test thread = engine thread: pre-load so both views answer from the live chunk (no FTP).
        surface.loadChunk(0L, 0L);
        hell.loadChunk(0L, 0L);

        var surfaceView = fx.engineService.chunkView(0L, 0L, 0L);
        var hellView = fx.engineService.chunkView(1L, 0L, 0L);

        assertAlignedWithLiveGenerator(surfaceView, surface);
        assertAlignedWithLiveGenerator(hellView, hell);

        int grass = surfaceView.getPalette().indexOf("grass");
        assertTrue(grass >= 0, "the palette names the grass tile");
        assertTrue(surfaceView.getPaletteTags().get(grass).contains(BUILDABLE_TAG_KEY),
                "surface grass carries the buildable tag from its generator tile");
        assertTrue(hellView.getPaletteTags().get(grass).contains(BUILDABLE_TAG_KEY),
                "hell grass carries the buildable tag from its own generator tile");
        // Names and tags are shared across dimensions; only the renders recolor.
        assertEquals(surfaceView.getPaletteTags(), hellView.getPaletteTags(),
                "the tag projection is dimension independent");

        // The JSON wire shape the client reads: paletteTags is an array of per-entry string arrays.
        var json = new ObjectMapper().valueToTree(surfaceView);
        var tags = json.get("paletteTags");
        assertNotNull(tags, "paletteTags must serialize");
        assertEquals(surfaceView.getPalette().size(), tags.size());
        assertTrue(tags.get(grass).isArray());
        assertEquals(1, tags.get(grass).size());
        assertEquals(BUILDABLE_TAG_KEY, tags.get(grass).get(0).asText());
        assertTrue(tags.get(surfaceView.getPalette().indexOf("water")).isArray(),
                "a tag-less tile still serializes an empty array");
        assertEquals(0, tags.get(surfaceView.getPalette().indexOf("water")).size());
    }

    // Every paletteTags entry must be the tag list of the same-named live generator tile, in
    // codec order: the alignment the client relies on to correlate paletteTags[i] with palette[i].
    private static void assertAlignedWithLiveGenerator(OcServerChunkView view,
            OcEngineDimension dimension) {
        var palette = view.getPalette();
        var paletteTags = view.getPaletteTags();
        var spawnPalette = dimension.getGenerator().getSpawnPalette();

        assertEquals(palette.size(), paletteTags.size(),
                "one tag list per palette entry");
        assertEquals(palette.size(), spawnPalette.size(),
                "the palette matches the dimension's spawn palette");
        for (int i = 0; i < palette.size(); i++) {
            assertEquals(spawnPalette.get(i).getNameKey(), palette.get(i),
                    "palette[" + i + "] is the spawn palette entry of the same name");
            assertEquals(spawnPalette.get(i).getTags().stream()
                            .map(tag -> tag.getNameKey()).toList(),
                    paletteTags.get(i),
                    "paletteTags[" + i + "] is the live tile's tag list");
        }
    }

    private static OcEngineTileTag buildableTag() {
        return new OcEngineTileTag(BUILDABLE_TAG_KEY,
                BUILDABLE_TAG_KEY + ".description", 0L, OcEngineTextures.DEFAULT_TEXTURE);
    }

}
