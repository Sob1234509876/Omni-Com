package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiRender;
import io.github.sob1234509876.oc.engine.api.render.OcEngineApiSingleColorRenderInstruction;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.render.OcEngineSingleColorRender;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The engine built-in content: the player entity (the API's only built-in entity), the 2x2
// warehouse and the minimal ore/ingot goods pair, all registered by init() alone — no plugin
// involved. One content family per @Test.
class OcEngineBuiltInContentTest {

    @Test
    @DisplayName("内置 player 实体：init 后无需插件即在册，可移动数值与显眼单色渲染齐备")
    void playerEntityIsBuiltIn() {
        OcEngine engine = OcEngineTestSupport.engine(1L);
        var type = (OcEngineEntity) engine.registryOf(OcEngineApiEntity.class)
                .get(OcEngine.PLAYER_ENTITY_NAME);
        assertEquals(OcEngine.PLAYER_ENTITY_NAME, type.getName());
        assertEquals(1d, type.getMaxSpeed(), "the built-in player walks one tile per tick");
        assertEquals(0.3d, type.getRadius(), "the built-in player is selectable at body scale");
        OcEngineTestSupport.assertAmount(100L, type.getMaxHealth());
        assertTrue(type.getMaxShield().isZero());
        // The built-in look is the single color pipeline with the striking gold.
        OcEngineApiRender render = type.getRender();
        assertInstanceOf(OcEngineSingleColorRender.class, render);
        var instruction = assertInstanceOf(OcEngineApiSingleColorRenderInstruction.class,
                render.getInstruction(null));
        assertEquals(OcEngine.PLAYER_RENDER_COLOR, instruction.getColor());
        assertEquals(0L, type.getCreationTime(), "built-in content stays deterministic");
    }

    @Test
    @DisplayName("内置 warehouse 建筑：2x2 足迹、一个 10000 容量双向库存地板")
    void warehouseBuildingIsBuiltIn() {
        OcEngine engine = OcEngineTestSupport.engine(2L);
        var type = (OcEngineBuilding) engine.registryOf(OcEngineApiBuilding.class)
                .get(OcEngine.WAREHOUSE_BUILDING_NAME);
        assertEquals(2, type.getWidth());
        assertEquals(2, type.getHeight());
        OcEngineTestSupport.assertAmount(500L, type.getMaxHealth());
        assertEquals(1, type.getInventories().size());
        var stock = type.getInventories().get(0);
        assertTrue(stock.isInputBus());
        assertTrue(stock.isOutputBus());
        OcEngineTestSupport.assertAmount(10000L, stock.getSize());
    }

    @Test
    @DisplayName("内置开局物资：iron-ore 与 iron-ingot 是引擎级物品类型")
    void startingGoodsItemsAreBuiltIn() {
        OcEngine engine = OcEngineTestSupport.engine(3L);
        var ore = (OcEngineItem) engine.registryOf(OcEngineApiItem.class)
                .get(OcEngine.IRON_ORE_ITEM_NAME);
        var ingot = (OcEngineItem) engine.registryOf(OcEngineApiItem.class)
                .get(OcEngine.IRON_INGOT_ITEM_NAME);
        assertEquals(OcEngine.IRON_ORE_ITEM_NAME, ore.getName());
        assertEquals(OcEngine.IRON_INGOT_ITEM_NAME, ingot.getName());
    }

    @Test
    @DisplayName("每引擎独立：两个引擎的内置 player 互不共享可变类型")
    void builtInsArePerEngine() {
        OcEngine first = OcEngineTestSupport.engine(4L);
        OcEngine second = OcEngineTestSupport.engine(5L);
        assertSame(first.registryOf(OcEngineApiEntity.class).get(OcEngine.PLAYER_ENTITY_NAME),
                first.registryOf(OcEngineApiEntity.class).get(OcEngine.PLAYER_ENTITY_NAME));
        assertNotSame(first.registryOf(OcEngineApiEntity.class).get(OcEngine.PLAYER_ENTITY_NAME),
                second.registryOf(OcEngineApiEntity.class).get(OcEngine.PLAYER_ENTITY_NAME),
                "each engine registered its own mutable built-in graph");
    }

}
