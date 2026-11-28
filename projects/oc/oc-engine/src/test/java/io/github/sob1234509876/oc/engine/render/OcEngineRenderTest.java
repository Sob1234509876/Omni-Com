package io.github.sob1234509876.oc.engine.render;

import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineTestSupport;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiEmptyRenderInstruction;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRenderInstruction;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Render layer: the text instruction format, the per kind singleton renders and the engine snapshot
 * stream. One behaviour group per @Test.
 */
class OcEngineRenderTest {

    @Test
    @DisplayName("文本渲染指令 toString 输出 kind:id:x:y 格式")
    void textInstructionFormat() {
        OcEngineTextRenderInstruction instruction =
                new OcEngineTextRenderInstruction("entity", "i7", 1.5d, 2.5d);
        assertEquals("entity:i7:1.5:2.5", instruction.toString());
        assertEquals("entity", instruction.getKind());
        assertEquals("i7", instruction.getId());
        assertEquals(1.5d, instruction.getX());
        assertEquals(2.5d, instruction.getY());
    }

    @Test
    @DisplayName("各类渲染单例产出对应 kind 指令；payload 非实例祖先时 id 为占位符")
    void perKindRendersEmitTheirKind() {
        OcEngine engine = OcEngineTestSupport.engine(1L);
        OcEngineEntityInstance instance = OcEngineInstances.instantiate(engine,
                OcEngineTestSupport.entity("shown"));

        assertEquals("entity:" + instance.getId() + ":3.0:4.0",
                OcEngineEntityRender.getInstance().getInstruction(3d, 4d, instance).toString());
        assertEquals("entity:" + instance.getId() + ":3.0:4.0", instance.getType().getRender()
                .getInstruction(3d, 4d, instance).toString());
        assertEquals("weather:-:0.0:0.0",
                OcEngineWeatherRender.getInstance().getInstruction(0d, 0d, null).toString(),
                "a weather type is not an instance ancestor, so the id placeholder stays");
        assertEquals("building:-:1.0:2.0",
                OcEngineBuildingRender.getInstance().getInstruction(1d, 2d, "foreign").toString());
        assertEquals("turret:-:0.0:0.0", OcEngineTurretRender.getInstance()
                .getInstruction(0d, 0d, null).toString());
        assertEquals("bullet:-:0.0:0.0", OcEngineBulletRender.getInstance()
                .getInstruction(0d, 0d, null).toString());
        assertEquals("pipe:-:0.0:0.0", OcEnginePipeRender.getInstance()
                .getInstruction(0d, 0d, null).toString());
        assertEquals("factory:-:0.0:0.0", OcEngineFactoryRender.getInstance()
                .getInstruction(0d, 0d, null).toString());
        assertEquals("builder:-:0.0:0.0", OcEngineBuilderRender.getInstance()
                .getInstruction(0d, 0d, null).toString());
        assertEquals("antibullet:-:0.0:0.0", OcEngineAntiBulletRender.getInstance()
                .getInstruction(0d, 0d, null).toString());
        assertEquals("portal:-:0.0:0.0", OcEnginePortalRender.getInstance()
                .getInstruction(0d, 0d, null).toString());
        assertEquals("", OcEngineApiEmptyRenderInstruction.INSTANCE.toString());
    }

    @Test
    @DisplayName("snapshot：天气、实体指令按确定性顺序产出，实例作为 payload")
    void snapshotStreamsTheLoadedWorld() {
        OcEngine engine = OcEngineTestSupport.engine(2L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance shown = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("shown"), dimension, 4L, 4L);

        List<OcEngineApiRenderInstruction> snapshot = engine.snapshot();
        assertEquals(2, snapshot.size(), "one weather instruction plus one entity instruction");
        assertEquals("weather:-:0.0:0.0", snapshot.get(0).toString());
        assertEquals("entity:" + shown.getId() + ":4.5:4.5", snapshot.get(1).toString());

        // A second engine with the same seed produces the identical stream (determinism contract).
        OcEngine twin = OcEngineTestSupport.engine(2L);
        OcEngineInstances.spawn(twin, OcEngineTestSupport.entity("shown"),
                OcEngineTestSupport.dimension(twin), 4L, 4L);
        List<OcEngineApiRenderInstruction> twinSnapshot = twin.snapshot();
        assertEquals(snapshot.toString(), twinSnapshot.toString());
        assertTrue(engine.getPipeline().describe().size() > 0);
    }
}
