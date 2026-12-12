package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.api.instruction.OcEngineApiInstructionMode;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemTag;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.server.api.instruction.OcServerApiInstruction;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

// The persisted instruction document to engine instruction translation: name, mode, amount and the
// item tag white list all round-trip; an instruction whose inventories are not loaded fails loudly
// (the startup path logs and skips it).
class OcServerInstructionRestoreTest {

    @Test
    @DisplayName("文档还原为 KEEP_STOCKED 指令，数量与白名单正确")
    void restoresKeepStockedInstruction() {
        var fx = OcServerTestSupport.fixture();
        var giver = fx.spawnPlayer(2, 2);
        var taker = fx.spawnPlayer(3, 3);

        var doc = new OcServerApiInstruction();
        doc.setName("flow");
        doc.setMode("KEEP_STOCKED");
        doc.setSourceInventoryId(OcServerEngineService.apiId(giver.getInventories().get(0).getId()));
        doc.setTargetInventoryId(OcServerEngineService.apiId(taker.getInventories().get(0).getId()));
        doc.setItemWhiteList(List.of("oc.servertest.item-tag.metal", "unknown-tag"));
        doc.setItemBlackList(List.of());
        doc.setAmount("5");
        doc.setLoops(4);
        doc.setIntervalTicks(25L);

        var instruction = fx.engineService.restoreInstruction(doc);

        assertEquals("flow", instruction.getName());
        assertEquals(OcEngineApiInstructionMode.KEEP_STOCKED, instruction.getMode());
        assertEquals(0, instruction.getAmount().compareTo(OcGggBigIntegerNumber.of(BigInteger.valueOf(5L))));
        assertEquals(4, instruction.getLoops());
        assertEquals(25L, instruction.getIntervalTicks());
        assertEquals(giver.getInventories().get(0).getId(), instruction.getSource().getId());
        assertEquals(taker.getInventories().get(0).getId(), instruction.getTarget().getId());
        assertEquals(2, instruction.getEntityWhiteList().size());
        assertEquals("oc.servertest.item-tag.metal", assertInstanceOf(OcEngineItemTag.class, instruction.getEntityWhiteList().get(0)).getNameKey());
    }

    @Test
    @DisplayName("TRANSFER 模式文档还原；库存未加载时拒绝")
    void restoresTransferModeAndRejectsMissingInventories() {
        var fx = OcServerTestSupport.fixture();
        var giver = fx.spawnPlayer(2, 2);
        var taker = fx.spawnPlayer(3, 3);

        var doc = new OcServerApiInstruction();
        doc.setName("flow");
        doc.setMode("TRANSFER");
        doc.setSourceInventoryId(OcServerEngineService.apiId(giver.getInventories().get(0).getId()));
        doc.setTargetInventoryId(OcServerEngineService.apiId(taker.getInventories().get(0).getId()));
        doc.setItemWhiteList(List.of());
        doc.setItemBlackList(List.of());
        doc.setAmount("9");

        var instruction = fx.engineService.restoreInstruction(doc);
        assertEquals(OcEngineApiInstructionMode.TRANSFER, instruction.getMode());

        var lost = new OcServerApiInstruction();
        lost.setName("lost");
        lost.setMode("TRANSFER");
        lost.setSourceInventoryId(4321L);
        lost.setTargetInventoryId(4322L);
        lost.setItemWhiteList(List.of());
        lost.setItemBlackList(List.of());
        lost.setAmount("1");

        assertThrows(IllegalStateException.class, () -> fx.engineService.restoreInstruction(lost));
    }

}
