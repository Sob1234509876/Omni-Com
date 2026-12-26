package io.github.sob1234509876.oc.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import java.math.BigInteger;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommandType;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiBuilding;
import io.github.sob1234509876.oc.server.api.registry.OcRegistryEntry;
import io.github.sob1234509876.oc.server.service.OcServerCommandRejected;
import io.github.sob1234509876.oc.server.service.OcServerContentService;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The wire contract pieces the client depends on: the registry's turret range, the building
// row's construction-state key, the build refusal wording and the order frame's pending count.
class OcServerWireContractTest {

    @Test
    @DisplayName("registry：坦克与炮台条目带 turretRange（瓦，= 子弹 lifespan × speed），士兵/仓库为 null")
    void registryEntriesCarryTheTurretRange() {
        var fx = OcServerTestSupport.fixture();
        // The server fixture carries no combat content, so the three shapes are registered here
        // the way the content plugin defines them: a tank (one cannon), a turret post (two
        // turrets — the larger reach wins) and a soldier (no turret).
        var shell = new io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet(
                "wire.shell", "the shell", 0L);
        shell.setLifespan(12L);
        shell.setSpeed(0.5d);
        var pea = new io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet(
                "wire.pea", "the pea", 0L);
        pea.setLifespan(4L);
        pea.setSpeed(0.25d);
        var tank = new OcEngineEntity("wire.tank", "the tank", 0L);
        tank.getTurrets().add(new io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret(
                "wire.tank-cannon", "the cannon", 0L, shell));
        var soldier = new OcEngineEntity("wire.soldier", "the soldier", 0L);
        var post = new io.github.sob1234509876.oc.engine.gt.OcEngineBuilding("wire.turret-post",
                "the post", 0L);
        post.getTurrets().add(new io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret(
                "wire.post-pea", "the pea arm", 0L, pea));
        post.getTurrets().add(new io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret(
                "wire.post-cannon", "the cannon arm", 0L, shell));
        fx.engine.registryOf(OcEngineApiEntity.class).put(tank.getNameKey(), tank);
        fx.engine.registryOf(OcEngineApiEntity.class).put(soldier.getNameKey(), soldier);
        fx.engine.registryOf(OcEngineApiBuilding.class).put(post.getNameKey(), post);
        var service = new OcServerContentService(fx.engine);

        var entities = service.registry("entity", null).getBody();
        var buildings = service.registry("building", null).getBody();

        assertEquals(6d, entry(entities, tank.getNameKey()).getTurretRange(),
                "the tank's range is its shell's lifespan x speed (12 x 0.5), in tiles");
        assertEquals(6d, entry(buildings, post.getNameKey()).getTurretRange(),
                "two turrets: the larger reach (6 over 1) wins");
        assertNull(entry(entities, soldier.getNameKey()).getTurretRange(),
                "a unit without a turret carries no range");
        assertNull(entry(buildings, OcServerTestContent.WAREHOUSE_BUILDING_KEY).getTurretRange(),
                "the warehouse carries no range");
    }

    private static OcRegistryEntry entry(List<OcRegistryEntry> entries, String name) {
        return entries.stream().filter(entry -> name.equals(entry.getName())).findFirst()
                .orElseThrow(() -> new AssertionError("no registry entry named " + name));
    }

    @Test
    @DisplayName("建筑行 JSON：施工态的键名是 isBuilding（不是 building），Mongo 字段名不变")
    void theConstructionStateSerializesAsIsBuilding() throws Exception {
        var building = new OcServerApiBuilding();
        building.setId(7L);
        building.setTypeName("warehouse");
        building.setBuilding(true);

        var json = new ObjectMapper().writeValueAsString(building);

        assertTrue(json.contains("\"isBuilding\":true"), "the wire key is isBuilding: " + json);
        assertFalse(json.contains("\"building\""), "the Lombok default key is not served: " + json);
        assertEquals("isBuilding", OcServerApiBuilding.IS_BUILDING_FIELD, "the document field stays");
    }

    @Test
    @DisplayName("BUILD 预检文案：材料不足时指出材料必须在建造者自己的输入背包里")
    void theBuildRefusalNamesTheBuildersPack() {
        var fx = OcServerTestSupport.fixture();
        var type = new OcEngineEntity("penniless-builder", "the penniless builder", 0L);
        var bag = new OcEngineInventory("penniless-builder-bag", "the bag", 0L);
        bag.setInputBus(true);
        bag.setOutputBus(true);
        type.getInventories().add(bag);
        var arm = new OcEngineBuilder("penniless-arm", "the arm", 0L);
        arm.setSpeed(OcGggBigIntegerNumber.of(BigInteger.ONE));
        type.getBuilders().add(arm);
        var builder = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0), 12, 12);
        ((OcEngineBuilderInstance) builder.getBuilders().get(0)).setOwner(builder);
        fx.engineService.claim(OcServerEngineService.apiId(builder.getId()), OcServerTestSupport.PLAYER);

        var command = fx.command(OcServerApiCommandType.BUILD);
        command.setComponentId(OcServerEngineService.apiId(builder.getBuilders().get(0).getId()));
        command.setRecipeName(OcServerTestContent.BUILD_WAREHOUSE_RECIPE_KEY);
        command.setDimensionId(0L);
        command.setX(20.5);
        command.setY(20.5);

        var rejected = assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.submitCommand(command));
        assertEquals(400, rejected.getStatus());
        assertTrue(rejected.getMessage().startsWith("insufficient inputs for "
                + OcServerTestContent.BUILD_WAREHOUSE_RECIPE_KEY + ": "), rejected.getMessage());
        assertTrue(rejected.getMessage().endsWith("the build materials must sit in the builder's own"
                + " input pack - transfer them there first"), rejected.getMessage());
    }

    @Test
    @DisplayName("order-update 帧：带 pending（排队数）与 order 摘要的 type=enter-portal")
    void theOrderFrameCarriesThePendingCount() {
        var fx = OcServerTestSupport.fixture();
        var unit = fx.spawnPlayer(12, 12);
        for (long[] target : new long[][]{{14, 12}, {14, 14}}) {
            var move = fx.command(OcServerApiCommandType.MOVE);
            move.setEntityId(OcServerEngineService.apiId(unit.getId()));
            move.setDimensionId(0L);
            move.setX(target[0] + 0.5);
            move.setY(target[1] + 0.5);
            move.setAppend(true);
            fx.engineService.submitCommand(move);
        }
        fx.engine.tick();
        fx.orderFrameService.afterTick(fx.engine);

        var frame = fx.orderFrameService.drainFrames().stream()
                .map(io.github.sob1234509876.oc.server.service.OcServerOrderFrameService.OrderFrame::frame)
                .filter(candidate -> "entity".equals(candidate.get("hostKind")))
                .findFirst().orElseThrow();
        assertEquals(1, ((Number) frame.get("pending")).intValue(), "one move waits behind the running one");
        assertEquals("running", frame.get("state"));
        @SuppressWarnings("unchecked")
        var current = (Map<String, Object>) frame.get("current");
        assertEquals("move", current.get("type"));
    }

}
