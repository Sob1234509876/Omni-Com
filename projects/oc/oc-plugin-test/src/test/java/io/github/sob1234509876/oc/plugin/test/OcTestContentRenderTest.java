package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRenderCommand;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRenderInstruction;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiSetAnimationFrameRenderCommand;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiSingleColorRenderInstruction;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiSleepRenderCommand;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.render.OcEngineTileRender;
import io.github.sob1234509876.oc.plugin.test.render.OcTestAnimatedRender;
import io.github.sob1234509876.oc.plugin.test.render.OcTestAnimationFrameInstruction;
import io.github.sob1234509876.oc.plugin.test.render.OcTestSetFrameRenderCommand;
import io.github.sob1234509876.oc.plugin.test.render.OcTestSingleColorRender;
import io.github.sob1234509876.oc.plugin.test.render.OcTestSleepRenderCommand;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Render form coverage: every render shape the content set carries — the engine's default
// text render (most types), the engine's per color tile render (the road) and the two
// plugin written forms (flat colored smelter, keyframe scripted soldier). One form per
// @Test.
class OcTestContentRenderTest {

    @Test
    @DisplayName("road tile 走引擎单色渲染路径：指令为 single-color 且颜色 #808080")
    void roadTileRendersThroughTheEngineSingleColorPath() {
        OcEngine engine = OcTestSupport.engine(1L);
        var road = OcTestSupport.tile(engine, OcTestContentFactory.ROAD_TILE_NAME);
        assertSame(OcEngineTileRender.of("#808080"), road.getRender(),
                "the engine's shared per color render, not a plugin type");

        OcEngineApiRenderInstruction instruction = road.getRender().getInstruction(0d, 0d, null);
        var singleColor = assertInstanceOf(OcEngineApiSingleColorRenderInstruction.class,
                instruction);
        assertEquals("#808080", singleColor.getColor());
        assertEquals("single-color", singleColor.getType());
        assertTrue(singleColor.getSprites().isEmpty(), "a flat fill has no sprites");
        assertEquals(1, singleColor.getLoops());
    }

    @Test
    @DisplayName("smelter 用插件单色渲染：指令为 single-color 且颜色对齐注册值")
    void smelterRendersThroughThePluginSingleColorForm() {
        OcEngine engine = OcTestSupport.engine(2L);
        var smelter = OcTestSupport.building(engine, OcTestContentFactory.SMELTER_BUILDING_NAME);
        var render = assertInstanceOf(OcTestSingleColorRender.class, smelter.getRender());
        assertEquals(OcTestContentFactory.SMELTER_COLOR, render.getColor());

        var instruction = assertInstanceOf(OcEngineApiSingleColorRenderInstruction.class,
                render.getInstruction(1d, 2d, smelter));
        assertEquals(OcTestContentFactory.SMELTER_COLOR, instruction.getColor());
    }

    @Test
    @DisplayName("soldier 用关键帧脚本渲染：sprites 非空、loops>1、前后命令含 set-animation-frame/sleep")
    void soldierCarriesTheKeyframeScriptRender() {
        OcEngine engine = OcTestSupport.engine(3L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcEngineEntityInstance soldier = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.SOLDIER_ENTITY_NAME),
                dimension, 4L, 4L);
        var render = assertInstanceOf(OcTestAnimatedRender.class, soldier.getType().getRender());

        var instruction = assertInstanceOf(OcTestAnimationFrameInstruction.class,
                render.getInstruction(4.5d, 4.5d, soldier));
        assertEquals(List.of(OcTestAnimatedRender.FRAME_ONE, OcTestAnimatedRender.FRAME_TWO),
                instruction.getSprites(), "the script names both frames");
        assertEquals(2, instruction.getLoops(), "the script loops more than once");
        assertEquals(List.of(
                        OcTestSetFrameRenderCommand.of(OcTestAnimatedRender.FRAME_ONE),
                        OcTestSleepRenderCommand.of(OcTestAnimatedRender.FRAME_ONE, 0.4d)),
                instruction.getBeforeMainRender(), "pin the first frame, then hold");
        assertEquals(List.of(
                        OcTestSetFrameRenderCommand.of(OcTestAnimatedRender.FRAME_TWO),
                        OcTestSleepRenderCommand.of(OcTestAnimatedRender.FRAME_TWO, 0.4d)),
                instruction.getAfterMainRender(), "advance to the second frame, then hold");

        // The command discriminators the client keys on.
        OcEngineApiRenderCommand first = instruction.getBeforeMainRender().get(0);
        assertEquals("set-animation-frame", first.getType());
        assertInstanceOf(OcEngineApiSetAnimationFrameRenderCommand.class, first);
        assertEquals("linear", ((OcEngineApiSetAnimationFrameRenderCommand) first).getAlgorithm());
        OcEngineApiRenderCommand second = instruction.getBeforeMainRender().get(1);
        assertEquals("sleep", second.getType());
        assertEquals(0.4d, assertInstanceOf(OcEngineApiSleepRenderCommand.class, second)
                .getSleepTime());
    }

    @Test
    @DisplayName("文本渲染保持 kind:id:x:y 契约：实体带实例 id，天气带占位符")
    void textRenderedTypesKeepTheTextInstructionContract() {
        OcEngine engine = OcTestSupport.engine(4L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcEngineEntityInstance avatar = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.AVATAR_ENTITY_NAME),
                dimension, 4L, 4L);
        assertEquals("entity:" + avatar.getId() + ":4.5:4.5",
                avatar.getType().getRender().getInstruction(4.5d, 4.5d, avatar).toString(),
                "the default entity render stays the text instruction");

        OcEngineEntityInstance hauler = OcEngineInstances.instantiate(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.HAULER_ENTITY_NAME));
        assertTrue(hauler.getType().getRender().getInstruction(1d, 1d, hauler).toString()
                        .startsWith("entity:" + hauler.getId() + ":"),
                "the hauler keeps the entity kind with its instance id");

        OcEngineEntityInstance builder = OcEngineInstances.instantiate(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.BUILDER_UNIT_ENTITY_NAME));
        assertTrue(builder.getType().getRender().getInstruction(0d, 0d, builder).toString()
                        .contains(":" + builder.getId() + ":"),
                "kind:id contract holds");

        var rain = OcTestSupport.weather(engine, OcTestContentFactory.RAIN_WEATHER_NAME);
        assertEquals("weather:-:0.0:0.0",
                rain.getRender().getInstruction(0d, 0d, null).toString(),
                "a weather type is no instance, so the id placeholder stays");
    }
}
