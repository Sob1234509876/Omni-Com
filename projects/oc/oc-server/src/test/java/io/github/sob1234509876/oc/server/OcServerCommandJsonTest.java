package io.github.sob1234509876.oc.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommandType;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayer;
import io.github.sob1234509876.oc.server.service.OcServerCommandService;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import io.github.sob1234509876.oc.server.service.OcServerPlayerService;
import io.github.sob1234509876.osa.api.OsaApiUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The JSON binding of POST /private/oc/command: a camelCase JSON body binds straight onto the
// OcServerApiCommand payload slots, the service stamps id/playerId/createTime server-side, the echo is
// JSON again, and a missing type answers the shared error contract without touching the engine.
class OcServerCommandJsonTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    @DisplayName("JSON body 反序列化：camelCase 全字段逐槽位绑定")
    void jsonBodyBindsEverySlot() throws Exception {
        var json = """
                {"entityId":5,"componentId":7,"sourceInventoryId":9,"targetInventoryId":11,
                 "recipeName":"smelt-iron","amount":"12","dimensionId":1,"x":3.5,"y":4.5,
                 "unitName":"player","actionName":"scout","rallyDimensionId":0,"rallyX":6.5,"rallyY":7.5,
                 "instructionName":"flow","instructionMode":"TRANSFER","itemTags":["metal","raw"],
                 "type":"TRAIN"}
                """;

        var command = mapper.readValue(json, OcServerApiCommand.class);

        assertEquals(OcServerApiCommandType.TRAIN, command.getType());
        assertEquals(5L, command.getEntityId());
        assertEquals(7L, command.getComponentId());
        assertEquals(9L, command.getSourceInventoryId());
        assertEquals(11L, command.getTargetInventoryId());
        assertEquals("smelt-iron", command.getRecipeName());
        assertEquals("12", command.getAmount());
        assertEquals(1L, command.getDimensionId());
        assertEquals(3.5, command.getX());
        assertEquals(4.5, command.getY());
        assertEquals("player", command.getUnitName());
        assertEquals("scout", command.getActionName());
        assertEquals(0L, command.getRallyDimensionId());
        assertEquals(6.5, command.getRallyX());
        assertEquals(7.5, command.getRallyY());
        assertEquals("flow", command.getInstructionName());
        assertEquals("TRANSFER", command.getInstructionMode());
        assertEquals(List.of("metal", "raw"), command.getItemTags());
    }

    @Test
    @DisplayName("缺 type 的 JSON 仍能绑定（type 留 null，服务端按契约回 400）")
    void jsonWithoutTypeBindsWithTypeNull() throws Exception {
        var command = mapper.readValue("{\"entityId\":1,\"x\":0,\"y\":0}", OcServerApiCommand.class);
        assertNull(command.getType());
    }

    @Test
    @DisplayName("type 杠式 JSON：kebab 名反序列化为枚举，旧式大写下划线仍可映射")
    void kebabCommandTypeBindsAndOldStyleStillMaps() throws Exception {
        assertEquals(OcServerApiCommandType.ATTACK_MOVE,
                mapper.readValue("{\"type\":\"attack-move\"}", OcServerApiCommand.class).getType());
        assertEquals(OcServerApiCommandType.INSTRUCTION_SET,
                mapper.readValue("{\"type\":\"instruction-set\"}", OcServerApiCommand.class).getType());
        assertEquals(OcServerApiCommandType.INSTRUCTION_CANCEL,
                mapper.readValue("{\"type\":\"instruction-cancel\"}", OcServerApiCommand.class).getType());
        assertEquals(OcServerApiCommandType.BOARD,
                mapper.readValue("{\"type\":\"board\"}", OcServerApiCommand.class).getType());
        assertEquals(OcServerApiCommandType.DEBARK,
                mapper.readValue("{\"type\":\"debark\"}", OcServerApiCommand.class).getType());
        // The legacy uppercase underscore spelling keeps binding through the same creator.
        assertEquals(OcServerApiCommandType.ATTACK_MOVE,
                mapper.readValue("{\"type\":\"ATTACK_MOVE\"}", OcServerApiCommand.class).getType());
        assertEquals(OcServerApiCommandType.TRAIN,
                mapper.readValue("{\"type\":\"TRAIN\"}", OcServerApiCommand.class).getType());

        // Serialization emits the kebab wire name for every constant.
        for (var type : OcServerApiCommandType.values()) {
            // A bare command cannot carry a type (NonNull), so bind one through the document.
            var withType = mapper.readValue("{\"type\":\"" + type.json() + "\"}", OcServerApiCommand.class);
            assertEquals(type, withType.getType());
            assertTrue(mapper.writeValueAsString(withType).contains("\"type\":\"" + type.json() + "\""),
                    "the JSON form of " + type + " must be the kebab wire name");
        }
    }

    @Test
    @DisplayName("submit 服务端盖 id/playerId/createTime，回显 JSON 全字段")
    void submitStampsServerSideFieldsAndEchoes() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);
        var service = new OcServerCommandService(fx.engineService, new OcServerTestDaos.MapCommandDao());

        var body = new OcServerApiCommand();
        body.setType(OcServerApiCommandType.MOVE);
        body.setEntityId(OcServerEngineService.apiId(player.getId()));
        body.setDimensionId(0L);
        body.setX(3d);
        body.setY(4d);
        // A client may send its own copies; they are overwritten.
        body.setId(-1L);
        body.setPlayerId(-1L);
        body.setCreateTime(-1L);

        var response = service.submit(currentPlayer(fx), body);

        assertEquals(200, response.getStatusCode().value());
        var echo = response.getBody();
        assertTrue(echo != null && echo.getId() > 0);
        assertEquals(OcServerTestSupport.PLAYER, echo.getPlayerId());
        assertTrue(echo.getCreateTime() > 0);
        assertEquals(OcServerApiCommandType.MOVE, echo.getType());
    }

    @Test
    @DisplayName("缺 type 的提交回 400 + description 头，不入库不进引擎")
    void submitWithoutTypeAnswersErrorContract() {
        var fx = OcServerTestSupport.fixture();
        var dao = new OcServerTestDaos.MapCommandDao();
        var service = new OcServerCommandService(fx.engineService, dao);

        var response = service.submit(currentPlayer(fx), new OcServerApiCommand());

        assertEquals(400, response.getStatusCode().value());
        assertEquals("type is required", response.getHeaders().getFirst("description"));
        assertEquals(0, dao.commands.size());
    }

    @Test
    @DisplayName("回显可整体序列化为 JSON（响应仍是 JSON 的 OcServerApiCommand）")
    void echoSerializesRoundTrip() throws Exception {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);
        var service = new OcServerCommandService(fx.engineService, new OcServerTestDaos.MapCommandDao());

        var body = mapper.readValue("""
                {"type":"ATTACK_MOVE","entityId":%d,"dimensionId":0,"x":8.5,"y":9.5}
                """.formatted(OcServerEngineService.apiId(player.getId())), OcServerApiCommand.class);

        ResponseEntity<OcServerApiCommand> response = service.submit(currentPlayer(fx), body);

        var json = mapper.writeValueAsString(response.getBody());
        var back = mapper.readValue(json, OcServerApiCommand.class);
        assertEquals(OcServerApiCommandType.ATTACK_MOVE, back.getType());
        assertEquals(8.5, back.getX());
        assertEquals(9.5, back.getY());
        assertEquals(back.getId(), body.getId());
    }

    // The controller pipeline: the OsaApiUser principal is resolved to the full player first.
    private OcServerApiPlayer currentPlayer(OcServerTestSupport.Fixture fx) {
        var players = new OcServerPlayerService(fx.playerDao, fx.engineService);
        var me = new OsaApiUser(List.of(), "", Long.toString(OcServerTestSupport.PLAYER));
        me.setId(OcServerTestSupport.PLAYER);
        return players.currentPlayer(me);
    }

}
