package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrier;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortal;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilder;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilderInstance;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactoryInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret;
import io.github.sob1234509876.oc.engine.instruction.OcEngineLogisticInstruction;
import io.github.sob1234509876.oc.engine.task.OcEngineAttackTask;
import io.github.sob1234509876.oc.engine.task.OcEngineBuildTask;
import io.github.sob1234509876.oc.engine.task.OcEngineLoadTask;
import io.github.sob1234509876.oc.engine.task.OcEngineMoveTask;
import io.github.sob1234509876.oc.engine.task.OcEnginePortalTask;
import io.github.sob1234509876.oc.engine.task.OcEngineProduceTask;
import io.github.sob1234509876.oc.engine.task.OcEngineTransferTask;
import io.github.sob1234509876.oc.engine.task.OcEngineUnloadTask;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.server.api.command.OcApiCommandType;
import io.github.sob1234509876.oc.server.service.OcServerCommandRejected;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Command to engine task/instruction translation over a real engine with the default content set:
 * each {@link OcApiCommandType} must produce the right engine task in the handoff queue (or the
 * right registry effect for the two instruction types).
 */
class OcServerCommandTranslationTest {

    private static final AtomicLong TYPE_IDS = new AtomicLong();

    private OcServerTestSupport.Fixture fixture() {
        return OcServerTestSupport.fixture();
    }

    @Test
    @DisplayName("MOVE 产成 OcEngineMoveTask，实体与目标坐标正确")
    void moveTranslatesToMoveTask() {
        var fx = fixture();
        var avatar = fx.spawnAvatar(2, 2);

        var command = fx.command(OcApiCommandType.MOVE);
        command.setEntityId(OcServerEngineService.apiId(avatar.getId()));
        command.setDimensionId(0L);
        command.setX(5.5);
        command.setY(6.5);

        var task = assertInstanceOf(OcEngineMoveTask.class, fx.engineService.submitCommand(command));
        assertEquals(avatar.getId(), task.getEntity().getId());
        assertEquals(5.5, task.getTargetX());
        assertEquals(6.5, task.getTargetY());
    }

    @Test
    @DisplayName("BUILD 产成 OcEngineBuildTask，配方与落点正确")
    void buildTranslatesToBuildTask() {
        var fx = fixture();
        var drone = spawnBuilder(fx, 2, 2);

        var command = fx.command(OcApiCommandType.BUILD);
        command.setComponentId(OcServerEngineService.apiId(drone.getBuilders().get(0).getId()));
        command.setRecipeName("build-warehouse");
        command.setDimensionId(0L);
        command.setX(3.0);
        command.setY(3.0);

        var task = assertInstanceOf(OcEngineBuildTask.class, fx.engineService.submitCommand(command));
        assertEquals("build-warehouse", task.getRecipe().getName());
        assertEquals(3L, task.getX());
        assertEquals(3L, task.getY());
    }

    @Test
    @DisplayName("PRODUCE 产成 OcEngineProduceTask，配方与数量正确")
    void produceTranslatesToProduceTask() {
        var fx = fixture();
        var worker = spawnFactory(fx, 2, 2);

        var command = fx.command(OcApiCommandType.PRODUCE);
        command.setComponentId(OcServerEngineService.apiId(worker.getFactories().get(0).getId()));
        command.setRecipeName("smelt-iron");
        command.setAmount("3");

        var task = assertInstanceOf(OcEngineProduceTask.class, fx.engineService.submitCommand(command));
        assertEquals("smelt-iron", task.getRecipe().getName());
        assertEquals(Natural.of(3L), task.getAmount());
    }

    @Test
    @DisplayName("ATTACK 产成 OcEngineAttackTask，目标取自位置附近的实体")
    void attackTranslatesToAttackTask() {
        var fx = fixture();
        var attacker = spawnTurret(fx, 2, 2);
        var target = fx.spawnAvatar(5, 5);

        var command = fx.command(OcApiCommandType.ATTACK);
        command.setEntityId(OcServerEngineService.apiId(attacker.getId()));
        command.setDimensionId(0L);
        command.setX(5.5);
        command.setY(5.5);

        var task = assertInstanceOf(OcEngineAttackTask.class, fx.engineService.submitCommand(command));
        assertEquals(target.getId(), task.getTarget().getId());
    }

    @Test
    @DisplayName("TRANSFER 产成 OcEngineTransferTask，物品与数量正确")
    void transferTranslatesToTransferTask() {
        var fx = fixture();
        var giver = fx.spawnAvatar(2, 2);
        var taker = fx.spawnAvatar(3, 3);

        var command = fx.command(OcApiCommandType.TRANSFER);
        command.setSourceInventoryId(OcServerEngineService.apiId(giver.getInventories().get(0).getId()));
        command.setTargetInventoryId(OcServerEngineService.apiId(taker.getInventories().get(0).getId()));
        command.setRecipeName("iron-ore");
        command.setAmount("2");

        var task = assertInstanceOf(OcEngineTransferTask.class, fx.engineService.submitCommand(command));
        assertEquals("iron-ore", task.getStack().getType().getName());
        assertEquals(Natural.of(2L), task.getStack().getAmount());
    }

    @Test
    @DisplayName("LOAD 产成 OcEngineLoadTask，按类型名收集载具主所在区块的实体")
    void loadTranslatesToLoadTask() {
        var fx = fixture();
        var carrier = spawnCarrier(fx, 2, 2);
        fx.spawnAvatar(4, 4);

        var command = fx.command(OcApiCommandType.LOAD);
        command.setEntityId(OcServerEngineService.apiId(carrier.getId()));
        command.setSourceInventoryId(OcServerEngineService.apiId(carrier.getInventories().get(0).getId()));
        command.setRecipeName("avatar");
        command.setAmount("5");

        var task = assertInstanceOf(OcEngineLoadTask.class, fx.engineService.submitCommand(command));
        assertEquals(1, task.getEntities().size());
        assertFalse(task.getEntities().get(0).getId().equals(carrier.getId()));
    }

    @Test
    @DisplayName("UNLOAD 产成 OcEngineUnloadTask，从载具已装载列表收集")
    void unloadTranslatesToUnloadTask() {
        var fx = fixture();
        var carrier = spawnCarrier(fx, 2, 2);
        var cargo = fx.spawnAvatar(3, 3);
        ((io.github.sob1234509876.oc.engine.gt.OcEngineCarrierInstance) carrier.getCarriers().get(0))
                .getEntities().add(cargo);

        var command = fx.command(OcApiCommandType.UNLOAD);
        command.setEntityId(OcServerEngineService.apiId(carrier.getId()));
        command.setAmount("5");

        var task = assertInstanceOf(OcEngineUnloadTask.class, fx.engineService.submitCommand(command));
        assertEquals(1, task.getEntities().size());
        assertEquals(cargo.getId(), task.getEntities().get(0).getId());
    }

    @Test
    @DisplayName("PORTAL 产成 OcEnginePortalTask")
    void portalTranslatesToPortalTask() {
        var fx = fixture();
        var traveller = spawnPortal(fx, 2, 2);

        var command = fx.command(OcApiCommandType.PORTAL);
        command.setEntityId(OcServerEngineService.apiId(traveller.getId()));
        command.setComponentId(OcServerEngineService.apiId(traveller.getPortals().get(0).getId()));

        var task = assertInstanceOf(OcEnginePortalTask.class, fx.engineService.submitCommand(command));
        assertEquals(traveller.getId(), task.getEntityInstance().getId());
    }

    @Test
    @DisplayName("INSTRUCTION_SET 注册常驻指令并持久化文档，tick 后进入指令注册表")
    void instructionSetRegistersAndPersists() {
        var fx = fixture();
        var giver = fx.spawnAvatar(2, 2);
        var taker = fx.spawnAvatar(3, 3);

        var command = fx.command(OcApiCommandType.INSTRUCTION_SET);
        command.setInstructionName("flow");
        command.setInstructionMode("KEEP_STOCKED");
        command.setSourceInventoryId(OcServerEngineService.apiId(giver.getInventories().get(0).getId()));
        command.setTargetInventoryId(OcServerEngineService.apiId(taker.getInventories().get(0).getId()));
        command.setAmount("7");
        command.setItemTags(List.of("metal"));

        fx.engineService.submitCommand(command);
        fx.engine.tick();

        assertTrue(fx.engine.getInstructions().containsKey("flow"));
        assertTrue(fx.instructionDao.existsById("flow"));

        var doc = fx.instructionDao.findById("flow").orElseThrow();
        assertEquals("KEEP_STOCKED", doc.getMode());
        assertEquals("7", doc.getAmount());
        assertEquals(List.of("metal"), doc.getItemWhiteList());
        assertEquals(OcServerTestSupport.PLAYER, fx.engineService.getInstructionOwners().get("flow"));
    }

    @Test
    @DisplayName("INSTRUCTION_CANCEL 注销指令并删除持久化文档")
    void instructionCancelRemovesInstruction() {
        var fx = fixture();
        var giver = fx.spawnAvatar(2, 2);
        var taker = fx.spawnAvatar(3, 3);

        var set = fx.command(OcApiCommandType.INSTRUCTION_SET);
        set.setInstructionName("flow");
        set.setInstructionMode("TRANSFER");
        set.setSourceInventoryId(OcServerEngineService.apiId(giver.getInventories().get(0).getId()));
        set.setTargetInventoryId(OcServerEngineService.apiId(taker.getInventories().get(0).getId()));
        set.setAmount("7");

        fx.engineService.submitCommand(set);
        fx.engine.tick();
        assertTrue(fx.engine.getInstructions().containsKey("flow"));

        var cancel = fx.command(OcApiCommandType.INSTRUCTION_CANCEL);
        cancel.setInstructionName("flow");

        fx.engineService.submitCommand(cancel);
        fx.engine.tick();

        assertFalse(fx.engine.getInstructions().containsKey("flow"));
        assertFalse(fx.instructionDao.existsById("flow"));
    }

    @Test
    @DisplayName("载荷槽缺失拒绝（400），未知实体拒绝（404）")
    void validationRejectsBadPayloads() {
        var fx = fixture();

        var missing = fx.command(OcApiCommandType.MOVE);
        missing.setDimensionId(0L);
        missing.setX(1d);
        missing.setY(1d);

        var rejected = assertThrows(OcServerCommandRejected.class, () -> fx.engineService.submitCommand(missing));
        assertEquals(400, rejected.getStatus());

        var unknown = fx.command(OcApiCommandType.MOVE);
        unknown.setEntityId(999L);
        unknown.setDimensionId(0L);
        unknown.setX(1d);
        unknown.setY(1d);

        var notFound = assertThrows(OcServerCommandRejected.class, () -> fx.engineService.submitCommand(unknown));
        assertEquals(404, notFound.getStatus());
    }

    @Test
    @DisplayName("指令名被其他玩家占用拒绝（403）")
    void instructionNameOwnedByAnotherPlayerRejected() {
        var fx = fixture();
        var giver = fx.spawnAvatar(2, 2);
        var taker = fx.spawnAvatar(3, 3);

        var first = fx.command(OcApiCommandType.INSTRUCTION_SET);
        first.setInstructionName("flow");
        first.setInstructionMode("TRANSFER");
        first.setSourceInventoryId(OcServerEngineService.apiId(giver.getInventories().get(0).getId()));
        first.setTargetInventoryId(OcServerEngineService.apiId(taker.getInventories().get(0).getId()));
        first.setAmount("1");
        fx.engineService.submitCommand(first);

        var second = fx.command(OcApiCommandType.INSTRUCTION_SET);
        second.setPlayerId(OcServerTestSupport.PLAYER + 1);
        second.setInstructionName("flow");
        second.setInstructionMode("TRANSFER");
        second.setSourceInventoryId(OcServerEngineService.apiId(giver.getInventories().get(0).getId()));
        second.setTargetInventoryId(OcServerEngineService.apiId(taker.getInventories().get(0).getId()));
        second.setAmount("1");

        var rejected = assertThrows(OcServerCommandRejected.class, () -> fx.engineService.submitCommand(second));
        assertEquals(403, rejected.getStatus());
    }

    // ---------- component-carrying entity builders ----------

    private OcEngineEntityInstance spawnBuilder(OcServerTestSupport.Fixture fx, long tileX, long tileY) {
        var type = new OcEngineEntity("builder-drone-" + TYPE_IDS.incrementAndGet(), "test builder drone", 0L);
        var bag = new OcEngineInventory("builder-bag", "test bag", 0L);
        bag.setInputBus(true);
        bag.setOutputBus(true);
        type.getInventories().add(bag);
        var builder = new OcEngineBuilder("builder", "test builder", 0L);
        builder.setSpeed(Natural.of(1L));
        type.getBuilders().add(builder);

        var instance = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0), tileX, tileY);
        ((OcEngineBuilderInstance) instance.getBuilders().get(0)).setOwner(instance);
        fx.engineService.claim(OcServerEngineService.apiId(instance.getId()), OcServerTestSupport.PLAYER);
        return instance;
    }

    private OcEngineEntityInstance spawnFactory(OcServerTestSupport.Fixture fx, long tileX, long tileY) {
        var type = new OcEngineEntity("factory-drone-" + TYPE_IDS.incrementAndGet(), "test factory drone", 0L);
        var bag = new OcEngineInventory("factory-bag", "test bag", 0L);
        bag.setInputBus(true);
        bag.setOutputBus(true);
        type.getInventories().add(bag);
        var factory = new OcEngineFactory("assembler", "test factory", 0L);
        factory.setBatchSize(Natural.of(1L));
        factory.setSpeedMultiplier(Natural.ONE);
        type.getFactories().add(factory);

        var instance = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0), tileX, tileY);
        ((OcEngineFactoryInstance) instance.getFactories().get(0)).setOwner(instance);
        fx.engineService.claim(OcServerEngineService.apiId(instance.getId()), OcServerTestSupport.PLAYER);
        return instance;
    }

    private OcEngineEntityInstance spawnTurret(OcServerTestSupport.Fixture fx, long tileX, long tileY) {
        var type = new OcEngineEntity("turret-drone-" + TYPE_IDS.incrementAndGet(), "test turret drone", 0L);
        var bullet = new OcEngineBullet("shell", "test bullet", 0L);
        bullet.setDamage(Natural.of(3L));
        bullet.setLifespan(20L);
        bullet.setSpeed(1d);
        bullet.setPowerNeededToDestroy(Natural.of(4L));
        var turret = new OcEngineTurret("turret", "test turret", 0L, bullet);
        turret.setTicksPerAttack(5);
        type.getTurrets().add(turret);

        var instance = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0), tileX, tileY);
        fx.engineService.claim(OcServerEngineService.apiId(instance.getId()), OcServerTestSupport.PLAYER);
        return instance;
    }

    private OcEngineEntityInstance spawnCarrier(OcServerTestSupport.Fixture fx, long tileX, long tileY) {
        var type = new OcEngineEntity("carrier-drone-" + TYPE_IDS.incrementAndGet(), "test carrier drone", 0L);
        var bag = new OcEngineInventory("carrier-bag", "test bag", 0L);
        bag.setInputBus(true);
        bag.setOutputBus(true);
        type.getInventories().add(bag);
        var carrier = new OcEngineCarrier("carrier", "test carrier", 0L);
        carrier.setMaxSize(Natural.of(10L));
        type.getCarriers().add(carrier);

        var instance = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0), tileX, tileY);
        ((io.github.sob1234509876.oc.engine.gt.OcEngineCarrierInstance) instance.getCarriers().get(0)).setOwner(instance);
        fx.engineService.claim(OcServerEngineService.apiId(instance.getId()), OcServerTestSupport.PLAYER);
        return instance;
    }

    private OcEngineEntityInstance spawnPortal(OcServerTestSupport.Fixture fx, long tileX, long tileY) {
        var type = new OcEngineEntity("portal-drone-" + TYPE_IDS.incrementAndGet(), "test portal drone", 0L);
        var portal = new OcEnginePortal("portal", "test portal", 0L);
        portal.setMaxFlow(Natural.of(10L));
        portal.setRate(1);
        type.getPortals().add(portal);

        var instance = OcEngineInstances.spawn(fx.engine, type, fx.engine.dimensions().get(0), tileX, tileY);
        fx.engineService.claim(OcServerEngineService.apiId(instance.getId()), OcServerTestSupport.PLAYER);
        return instance;
    }

}
