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
import io.github.sob1234509876.oc.plugin.test.render.OcTestSetEnvironmentRenderCommand;
import io.github.sob1234509876.oc.plugin.test.render.OcTestSetFrameRenderCommand;
import io.github.sob1234509876.oc.plugin.test.render.OcTestSingleColorRender;
import io.github.sob1234509876.oc.plugin.test.render.OcTestSleepRenderCommand;
import io.github.sob1234509876.oc.plugin.test.render.OcTestTankInstruction;
import io.github.sob1234509876.oc.plugin.test.render.OcTestTankRender;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Render form coverage: every render shape the content set carries — the engine's default
// text render (most types), the engine's per color tile render (the road) and the three
// plugin written forms (flat colored smelter, keyframe scripted soldier, tank with the live
// turret layer). One form per @Test.
class OcTestContentRenderTest {

    @Test
    @DisplayName("road tile 走引擎单色渲染路径：指令为 single-color 且颜色 #808080")
    void roadTileRendersThroughTheEngineSingleColorPath() {
        OcEngine engine = OcTestSupport.engine(1L);
        var road = OcTestSupport.tile(engine, OcTestContentFactory.ROAD_TILE_NAME);
        assertSame(OcEngineTileRender.of("#8b6f47"), road.getRender(),
                "the engine's shared per color render, not a plugin type");

        OcEngineApiRenderInstruction instruction = road.getRender().getInstruction(null);
        var singleColor = assertInstanceOf(OcEngineApiSingleColorRenderInstruction.class,
                instruction);
        assertEquals("#8b6f47", singleColor.getColor());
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
                render.getInstruction(smelter));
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
                render.getInstruction(soldier));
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
    @DisplayName("文本渲染保持 kind:id 契约：实体带实例 id，天气带占位符；player 走引擎内置单色")
    void textRenderedTypesKeepTheTextInstructionContract() {
        OcEngine engine = OcTestSupport.engine(4L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcEngineEntityInstance player = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.PLAYER_ENTITY_NAME),
                dimension, 4L, 4L);
        // The player body keeps the engine's built-in single color look — the plugin enriches
        // the type (art, faction, components) but never swaps its render.
        var playerInstruction = assertInstanceOf(OcEngineApiSingleColorRenderInstruction.class,
                player.getType().getRender().getInstruction(player));
        assertEquals(OcEngine.PLAYER_RENDER_COLOR,
                playerInstruction.getColor(), "the built-in striking gold");

        OcEngineEntityInstance truck = OcEngineInstances.instantiate(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.BASE_TRUCK_ENTITY_NAME));
        assertTrue(truck.getType().getRender().getInstruction(truck).toString()
                        .startsWith("entity:" + truck.getId()),
                "the base truck keeps the entity kind with its instance id");

        OcEngineEntityInstance builder = OcEngineInstances.instantiate(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.BUILDER_UNIT_ENTITY_NAME));
        assertEquals("entity:" + builder.getId(),
                builder.getType().getRender().getInstruction(builder).toString(),
                "kind:id contract holds");

        var rain = OcTestSupport.weather(engine, OcTestContentFactory.RAIN_WEATHER_NAME);
        assertEquals("weather:-",
                rain.getRender().getInstruction(null).toString(),
                "a weather type is no instance, so the id placeholder stays");
    }

    @Test
    @DisplayName("tank 用插件渲染：主 sprites 为 hull+turret，set-environment 命令携带炮塔实例的 rotation")
    void tankRendersItsTurretLayerFromTheTurretInstance() {
        OcEngine engine = OcTestSupport.engine(5L);
        OcEngineDimension dimension = OcTestSupport.dimension(engine);
        OcEngineEntityInstance tank = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.TANK_ENTITY_NAME),
                dimension, 4L, 4L);
        var render = assertInstanceOf(OcTestTankRender.class, tank.getType().getRender());

        // Park the turret at a distinctive heading before the draw, the way the combat
        // system's aiming would.
        tank.getTurrets().get(0).setRotation(0.25d);
        var instruction = assertInstanceOf(OcTestTankInstruction.class,
                render.getInstruction(tank));
        assertEquals(List.of(OcTestTankRender.HULL_SPRITE, OcTestTankRender.TURRET_SPRITE),
                instruction.getSprites(), "hull and turret are both named on the main render");
        assertEquals(1, instruction.getLoops(), "a static draw loops once");
        assertTrue(instruction.getAfterMainRender().isEmpty(), "no trailing commands");

        // The set-environment command in front carries the turret rotation read from the
        // turret instance, plus the turret texture name.
        assertEquals(1, instruction.getBeforeMainRender().size());
        OcEngineApiRenderCommand command = instruction.getBeforeMainRender().get(0);
        assertEquals("set-environment", command.getType());
        var environment = assertInstanceOf(OcTestSetEnvironmentRenderCommand.class, command);
        assertEquals(0.25d, environment.getRotation(), 1e-9d,
                "the rotation comes from the turret instance");
        assertEquals(OcTestTankRender.TURRET_SPRITE, environment.getTextureName(),
                "the command names the turret texture");
        assertTrue(environment.getTexture().isEmpty(),
                "no real texture asset behind the test content");

        // A foreign payload still draws: the turret parks at rotation zero.
        var bare = assertInstanceOf(OcTestTankInstruction.class,
                render.getInstruction(null));
        assertEquals(0d, ((OcTestSetEnvironmentRenderCommand) bare.getBeforeMainRender().get(0))
                .getRotation(), 1e-9d, "unknown payloads draw the turret parked");
    }
}
