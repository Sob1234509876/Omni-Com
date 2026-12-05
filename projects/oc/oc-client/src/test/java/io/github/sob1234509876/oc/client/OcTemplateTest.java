package io.github.sob1234509876.oc.client;

import io.github.sob1234509876.oc.client.exception.OcClientError;
import io.github.sob1234509876.oc.server.api.command.OcApiCommandType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import java.io.IOException;
import java.util.List;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * REST template checks against a stubbed {@link RestClient} (MockRestServiceServer): the
 * bootstrap/chunk composite deserialization, the command form encoding against the
 * {@code OcServerCommandService} field names, the description-header error contract with its
 * {@code /error}-JSON and status-phrase fallbacks, and the Bearer attachment -- no network
 * involved.
 */
class OcTemplateTest {

    private static final String BASE = "http://localhost:8082";

    @Test
    void getWorldParsesBootstrapComposite() {
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/public/world/bootstrap"))
                .andRespond(withSuccess("""
                        {"world":{"id":"default","creationTime":1735689600000,"contentVersion":1,"seed":42},
                         "dimensions":[{"id":1,"name":"overworld","seed":42},{"id":2,"name":"underworld","seed":43}]}
                        """, MediaType.APPLICATION_JSON));

        var bootstrap = mock.template().getWorld();

        assertEquals("default", bootstrap.world().getId());
        assertEquals(42, bootstrap.world().getSeed());
        assertEquals(2, bootstrap.dimensions().size());
        assertEquals(1, bootstrap.dimensions().get(0).getId());
        assertEquals("underworld", bootstrap.dimensions().get(1).getName());
        mock.server().verify();
    }

    @Test
    void worldFailsFastOnEmptyResponseBody() {
        // requestJson is @Nullable for the empty-2xx case (the orders endpoint relies on it);
        // getWorld must fail loudly on an empty body instead of returning a lying null.
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/public/world/bootstrap"))
                .andRespond(withSuccess());

        var exception = assertThrows(NullPointerException.class, () -> mock.template().getWorld());

        assertTrue(exception.getMessage().contains("bootstrap response body was empty"));
        mock.server().verify();
    }

    @Test
    void getChunkParsesPaletteIndicesEntitiesAndBuildings() {
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/public/chunk?dimensionId=1&x=2&y=3"))
                .andRespond(withSuccess("""
                        {"dimensionId":1,"x":2,"y":3,"creationDate":1735689600000,
                         "palette":["water","sand","grass","forest","hill","rock"],
                         "indices":[0,1,2,1,0,2,2,2,2],
                         "entities":[{"id":10,"typeName":"carrier","dimensionId":1,"x":130.5,"y":131.5,"rotation":90.0,"health":"100","shield":"0"}],
                         "buildings":[{"id":20,"typeName":"factory","dimensionId":1,"x":128,"y":128,"width":3,"height":3,"health":"500","shield":"50"}]}
                        """, MediaType.APPLICATION_JSON));

        var chunk = mock.template().getChunk(1, 2, 3);

        assertEquals(1, chunk.getDimensionId());
        assertEquals(2, chunk.getX());
        assertEquals(3, chunk.getY());
        assertArrayEquals(new String[]{"water", "sand", "grass", "forest", "hill", "rock"}, chunk.getPalette().toArray());
        assertArrayEquals(new int[]{0, 1, 2, 1, 0, 2, 2, 2, 2}, chunk.getIndices());
        assertEquals(1, chunk.getEntities().size());
        assertEquals(10, chunk.getEntities().get(0).getId());
        assertEquals(130.5, chunk.getEntities().get(0).getX());
        assertEquals("100", chunk.getEntities().get(0).getHealth());
        assertEquals(1, chunk.getBuildings().size());
        assertEquals("factory", chunk.getBuildings().get(0).getTypeName());
        assertEquals(3, chunk.getBuildings().get(0).getWidth());
        mock.server().verify();
    }

    @Test
    void getEntitiesSendsChunkParamsAndParsesEntityList() {
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/public/entities?dimensionId=1&x=0&y=0"))
                .andRespond(withSuccess("""
                        [{"id":11,"typeName":"carrier","dimensionId":1,"x":1.5,"y":2.5,"rotation":0.0,"health":"80","shield":"20"}]
                        """, MediaType.APPLICATION_JSON));

        var entities = mock.template().getEntities(1, 0, 0);

        assertEquals(1, entities.size());
        assertEquals(11, entities.get(0).getId());
        assertEquals("20", entities.get(0).getShield());
        mock.server().verify();
    }

    @Test
    void submitCommandPostsJsonBodyAndParsesEcho() {
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/private/command"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer osa-token"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().string(allOf(
                        containsString("\"type\":\"move\""),
                        containsString("\"entityId\":5"),
                        containsString("\"dimensionId\":1"),
                        containsString("\"x\":3.5"),
                        containsString("\"y\":4.5"))))
                .andRespond(withSuccess("""
                        {"id":1234567890123,"playerId":7,"type":"MOVE","createTime":1735689600000,
                         "entityId":5,"componentId":null,"sourceInventoryId":null,"targetInventoryId":null,
                         "recipeName":null,"amount":null,"dimensionId":1,"x":3.5,"y":4.5,
                         "unitName":null,"actionName":null,"rallyDimensionId":null,"rallyX":null,"rallyY":null,
                         "instructionName":null,"instructionMode":null,"itemTags":null}
                        """, MediaType.APPLICATION_JSON));

        var mockTemplate = mock.template();
        mockTemplate.setJwt("osa-token");
        var command = mockTemplate.submitCommand(OcApiCommandType.MOVE, 5L, null, null, null,
                null, null, 1L, 3.5, 4.5, null, null, null, null, null, null, null, null, 0, 0L);

        assertEquals(1234567890123L, command.getId());
        assertEquals(7, command.getPlayerId());
        assertEquals(OcApiCommandType.MOVE, command.getType());
        assertEquals(5, command.getEntityId());
        assertEquals(1, command.getDimensionId());
        assertEquals(3.5, command.getX());
        assertNull(command.getItemTags());
        mock.server().verify();
    }

    @Test
    void submitCommandSendsInstructionSetSlotsAndItemTagArray() {
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/private/command"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().string(allOf(
                        containsString("\"type\":\"instruction-set\""),
                        containsString("\"instructionName\":\"resupply\""),
                        containsString("\"instructionMode\":\"balanced\""),
                        containsString("\"sourceInventoryId\":11"),
                        containsString("\"targetInventoryId\":22"),
                        containsString("\"amount\":\"100\""),
                        containsString("\"itemTags\":[\"iron\",\"copper\"]"),
                        containsString("\"loops\":2"),
                        containsString("\"intervalTicks\":30"))))
                .andRespond(withSuccess("""
                        {"id":1234567890124,"playerId":7,"type":"instruction-set","createTime":1735689600000,
                         "instructionName":"resupply","instructionMode":"balanced","sourceInventoryId":11,
                         "targetInventoryId":22,"amount":"100","itemTags":["iron","copper"],
                         "loops":2,"intervalTicks":30}
                        """, MediaType.APPLICATION_JSON));

        var mockTemplate = mock.template();
        mockTemplate.setJwt("osa-token");
        var command = mockTemplate.submitCommand(OcApiCommandType.INSTRUCTION_SET, null, null, 11L, 22L,
                null, "100", null, null, null, "resupply", "balanced", List.of("iron", "copper"),
                null, null, null, null, null, 2, 30L);

        assertEquals("resupply", command.getInstructionName());
        assertEquals("balanced", command.getInstructionMode());
        assertArrayEquals(new String[]{"iron", "copper"}, command.getItemTags().toArray());
        assertEquals(2, command.getLoops());
        assertEquals(30L, command.getIntervalTicks());
        mock.server().verify();
    }

    @Test
    void submitCommandSendsTrainSlotsWithRallyPoint() {
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/private/command"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().string(allOf(
                        containsString("\"type\":\"train\""),
                        containsString("\"componentId\":3"),
                        containsString("\"recipeName\":\"train-avatar\""),
                        containsString("\"rallyDimensionId\":0"),
                        containsString("\"rallyX\":6.5"),
                        containsString("\"rallyY\":4.0"))))
                .andRespond(withSuccess("""
                        {"id":1234567890125,"playerId":7,"type":"train","createTime":1735689600000,
                         "componentId":3,"recipeName":"train-avatar","rallyDimensionId":0,"rallyX":6.5,"rallyY":4.0}
                        """, MediaType.APPLICATION_JSON));

        var mockTemplate = mock.template();
        mockTemplate.setJwt("osa-token");
        var command = mockTemplate.submitCommand(OcApiCommandType.TRAIN, null, 3L, null, null,
                "train-avatar", null, null, null, null, null, null, null,
                null, null, 0L, 6.5, 4.0, 0, 0L);

        assertEquals("train-avatar", command.getRecipeName());
        assertEquals(0L, command.getRallyDimensionId());
        assertEquals(6.5, command.getRallyX());
        assertEquals(4.0, command.getRallyY());
        mock.server().verify();
    }

    @Test
    void submitCommandSendsBoardAndDebarkSlots() {
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/private/command"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().string(allOf(
                        containsString("\"type\":\"board\""),
                        containsString("\"entityId\":9"),
                        containsString("\"componentId\":7"))))
                .andRespond(withSuccess(
                        "{\"id\":1,\"playerId\":7,\"type\":\"board\",\"createTime\":0,\"entityId\":9,\"componentId\":7}",
                        MediaType.APPLICATION_JSON));
        // Second expectation on the same mock: the DEBARK command right after (carrier slot only).
        mock.server().expect(requestTo(BASE + "/private/command"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(allOf(
                        containsString("\"type\":\"debark\""),
                        containsString("\"componentId\":7"))))
                .andRespond(withSuccess(
                        "{\"id\":2,\"playerId\":7,\"type\":\"debark\",\"createTime\":0,\"componentId\":7}",
                        MediaType.APPLICATION_JSON));

        var mockTemplate = mock.template();
        var board = mockTemplate.submitCommand(OcApiCommandType.BOARD, 9L, 7L, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null, 0, 0L);
        var debark = mockTemplate.submitCommand(OcApiCommandType.DEBARK, null, 7L, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null, 0, 0L);

        assertEquals(OcApiCommandType.BOARD, board.getType());
        assertEquals(OcApiCommandType.DEBARK, debark.getType());
        assertEquals(9L, board.getEntityId());
        assertEquals(7L, debark.getComponentId());
        mock.server().verify();
    }

    @Test
    void submitCommandSendsAttackMoveAndActionSlots() {
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/private/command"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(allOf(
                        containsString("\"type\":\"attack-move\""),
                        containsString("\"entityId\":9"),
                        containsString("\"x\":7.0"))))
                .andRespond(withSuccess("{\"id\":1,\"playerId\":7,\"type\":\"ATTACK_MOVE\",\"createTime\":0}",
                        MediaType.APPLICATION_JSON));
        // Second expectation on the same mock: the ACTION command right after.
        mock.server().expect(requestTo(BASE + "/private/command"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(allOf(
                        containsString("\"type\":\"action\""),
                        containsString("\"entityId\":9"),
                        containsString("\"actionName\":\"scout\""))))
                .andRespond(withSuccess(
                        "{\"id\":2,\"playerId\":7,\"type\":\"ACTION\",\"createTime\":0,\"actionName\":\"scout\"}",
                        MediaType.APPLICATION_JSON));

        var mockTemplate = mock.template();
        var attackMove = mockTemplate.submitCommand(OcApiCommandType.ATTACK_MOVE, 9L, null, null, null,
                null, null, 0L, 7.0, 8.0, null, null, null, null, null, null, null, null, 0, 0L);
        var action = mockTemplate.submitCommand(OcApiCommandType.ACTION, 9L, null, null, null,
                null, null, null, null, null, null, null, null,
                null, "scout", null, null, null, 0, 0L);

        assertEquals(OcApiCommandType.ATTACK_MOVE, attackMove.getType());
        assertEquals("scout", action.getActionName());
        mock.server().verify();
    }

    @Test
    void getOrdersFetchesSnapshotMap() {
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/private/orders?entityId=5"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer osa-token"))
                .andRespond(withSuccess("""
                        {"current":{"type":"move","issuer":"7","timeout":0,"totalWork":"4",
                          "destinationX":5,"destinationY":6},
                         "progress":"2","fraction":0.5,"state":"running",
                         "pending":[{"type":"attack-move","issuer":"7"}]}
                        """, MediaType.APPLICATION_JSON));

        var mockTemplate = mock.template();
        mockTemplate.setJwt("osa-token");
        var orders = mockTemplate.getOrders(5);

        assertEquals("running", orders.get("state"));
        assertEquals("2", orders.get("progress"));
        assertEquals(0.5, orders.get("fraction"));
        @SuppressWarnings("unchecked")
        var current = (java.util.Map<String, Object>) orders.get("current");
        assertEquals("move", current.get("type"));
        assertEquals(5, current.get("destinationX"));
        mock.server().verify();
    }

    @Test
    void getPlayerAttachesBearerJwtAndParsesPlayer() {
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/private/player"))
                .andExpect(header("Authorization", "Bearer osa-token"))
                .andRespond(withSuccess("{\"id\":7,\"joinTime\":1735689600000,\"currentDimensionId\":1}", MediaType.APPLICATION_JSON));

        var mockTemplate = mock.template();
        mockTemplate.setJwt("osa-token");
        var player = mockTemplate.getPlayer();

        assertEquals(7, player.getId());
        assertEquals(1735689600000L, player.getJoinTime());
        assertEquals(1, player.getCurrentDimensionId());
        mock.server().verify();
    }

    @Test
    void getInstructionsParsesInstructionList() {
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/private/instructions"))
                .andExpect(header("Authorization", "Bearer osa-token"))
                .andRespond(withSuccess("""
                        [{"name":"resupply","mode":"balanced","sourceInventoryId":11,"targetInventoryId":22,
                          "itemWhiteList":["iron"],"itemBlackList":[],"amount":"100"}]
                        """, MediaType.APPLICATION_JSON));

        var mockTemplate = mock.template();
        mockTemplate.setJwt("osa-token");
        var instructions = mockTemplate.getInstructions();

        assertEquals(1, instructions.size());
        assertEquals("resupply", instructions.get(0).getName());
        assertEquals("balanced", instructions.get(0).getMode());
        assertEquals(11, instructions.get(0).getSourceInventoryId());
        assertArrayEquals(new String[]{"iron"}, instructions.get(0).getItemWhiteList().toArray());
        mock.server().verify();
    }

    @Test
    @DisplayName("errors surface as OcClientError: description header, then /error JSON, then the status phrase")
    void errorContractFallsBackFromHeaderToJsonToPhrase() {
        // Tier 1: the shared description header contract. One mock per tier -- expectations
        // must all be declared before the first request.
        var withHeader = new MockServerRestClientBuilder();
        var descriptionHeaders = new HttpHeaders();
        descriptionHeaders.set("description", "Dimension not found");
        withHeader.server().expect(requestTo(BASE + "/public/chunk?dimensionId=5&x=0&y=0"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).headers(descriptionHeaders));
        var error = assertThrows(OcClientError.class, () -> withHeader.template().getChunk(5, 0, 0));
        assertEquals(404, error.getStatus());
        assertEquals("Dimension not found", error.getDescription());
        assertEquals("Dimension not found", error.getMessage());

        // Tier 2: Spring's default /error JSON when the header is missing.
        var withErrorJson = new MockServerRestClientBuilder();
        withErrorJson.server().expect(requestTo(BASE + "/private/player"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"timestamp\":\"2026-01-01T00:00:00.000+00:00\",\"status\":403,\"error\":\"Forbidden\",\"path\":\"/private/player\"}"));
        var jsonFallback = withErrorJson.template();
        jsonFallback.setJwt("jwt-2");
        var forbidden = assertThrows(OcClientError.class, jsonFallback::getPlayer);
        assertEquals(403, forbidden.getStatus());
        assertEquals("Forbidden", forbidden.getDescription());

        // Tier 3: neither header nor JSON body -- the status phrase keeps the message non-blank.
        var emptyBody = new MockServerRestClientBuilder();
        emptyBody.server().expect(requestTo(BASE + "/public/world/bootstrap"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        var unavailable = assertThrows(OcClientError.class, () -> emptyBody.template().getWorld());
        assertEquals(503, unavailable.getStatus());
        assertEquals("Service Unavailable", unavailable.getDescription());

        withHeader.server().verify();
        withErrorJson.server().verify();
        emptyBody.server().verify();
    }

    @Test
    void transportFailureMapsToStatusZero() {
        var mock = new MockServerRestClientBuilder();
        mock.server().expect(requestTo(BASE + "/public/entities?dimensionId=1&x=0&y=0"))
                .andRespond(withException(new IOException("connection refused")));

        var error = assertThrows(OcClientError.class, () -> mock.template().getEntities(1, 0, 0));

        // The transport layer wraps the failure into a ResourceAccessException; the request layer
        // maps it to status 0 and keeps the underlying message as description.
        assertEquals(0, error.getStatus());
        assertTrue(error.getDescription() != null && error.getDescription().contains("connection refused"));
        mock.server().verify();
    }

}
