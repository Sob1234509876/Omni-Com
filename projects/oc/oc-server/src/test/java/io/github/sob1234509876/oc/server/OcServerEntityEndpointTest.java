package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntity;
import io.github.sob1234509876.oc.server.service.OcServerCommandRejected;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import io.github.sob1234509876.oc.server.service.OcServerEventBusService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

// The entity surfaces the client reads existing state through: GET /public/oc/entities with
// world tile coordinates (the tile-to-chunk floorDiv fix — the caller passes a camera or player
// position, not a chunk address) and the subscription snapshot content behind the event bus's
// subscribe answer.
class OcServerEntityEndpointTest {

    @Test
    @DisplayName("entity?id：完整投影（含详情四槽位），跨已加载维度解析；未存活 id 404")
    void entityViewAnswersTheFullProjection() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);
        long id = OcServerEngineService.apiId(player.getId());

        var view = (OcServerApiEntity) fx.engineService.entityViewById(id);

        assertEquals(id, view.getId());
        assertEquals(OcServerTestContent.PLAYER_ENTITY_KEY, view.getTypeName());
        assertNotNull(view.getInventories(), "the projection carries the detail slots");
        assertEquals(1, view.getInventories().size());
        assertNull(view.getFactory(), "a type without a factory answers a null slot");

        var missing = assertThrows(OcServerCommandRejected.class,
                () -> fx.engineService.entityViewById(999999L));
        assertEquals(404, missing.getStatus());
    }

    @Test
    @DisplayName("entities：瓦片坐标定位所在区块，已加载区块回答其实体列表")
    void tileCoordinatesAddressTheContainingChunk() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);

        // Tile (5, 5) sits in chunk (0, 0) — the same chunk the player stands in.
        var entities = fx.engineService.entitiesOfChunk(0, 5, 5);

        assertEquals(1, entities.size());
        assertEquals(OcServerEngineService.apiId(player.getId()), row(entities, 0).getId());
        assertEquals(OcServerTestContent.PLAYER_ENTITY_KEY,
                row(entities, 0).getTypeName());
        assertEquals(0L, row(entities, 0).getDimensionId());
    }

    @Test
    @DisplayName("entities：64 外的瓦片落入下一个区块，只回答那个区块的实体")
    void tilesPastTheChunkEdgeAddressTheNextChunk() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);
        var neighbor = fx.spawnPlayer(70, 0);

        // Tile (70, 0) is chunk (1, 0) (floorDiv(70, 64)); the player's chunk stays (0, 0).
        var neighborChunk = fx.engineService.entitiesOfChunk(0, 70, 0);
        var playerChunk = fx.engineService.entitiesOfChunk(0, 2, 2);

        assertEquals(1, neighborChunk.size());
        assertEquals(OcServerEngineService.apiId(neighbor.getId()), row(neighborChunk, 0).getId());
        assertEquals(1, playerChunk.size());
        assertEquals(OcServerEngineService.apiId(player.getId()), row(playerChunk, 0).getId());
    }

    @Test
    @DisplayName("entitiesOfDimension：返回该维度已加载区块的全部实体 DTO")
    void dimensionSnapshotEnumeratesTheLoadedChunks() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);

        var entities = fx.engineService.entitiesOfDimension(0);

        assertEquals(1, entities.size());
        assertEquals(OcServerEngineService.apiId(player.getId()), row(entities, 0).getId());
        assertEquals(0L, row(entities, 0).getDimensionId());
        assertEquals(player.getLocation().getX(), row(entities, 0).getX());
        assertEquals(player.getLocation().getY(), row(entities, 0).getY());
    }

    @Test
    @DisplayName("snapshotOfDimension：携带引擎 tick 与实体 DTO，未知维度拒绝")
    void snapshotCarriesTheTickAndTheEntities() {
        var fx = OcServerTestSupport.fixture();
        var player = fx.spawnPlayer(2, 2);
        fx.engine.tick();

        var snapshot = fx.engineService.snapshotOfDimension(0);

        assertEquals(fx.engine.getTick(), snapshot.tick());
        assertEquals(1, snapshot.entities().size());
        assertEquals(OcServerEngineService.apiId(player.getId()), snapshot.entities().get(0).getId());

        assertThrows(OcServerCommandRejected.class, () -> fx.engineService.snapshotOfDimension(9));
    }

    @Test
    @DisplayName("snapshot record 记录 tick 与实体，供事件总线组装 snapshot 帧")
    void snapshotRecordCarriesItsFieldsThrough() {
        var entity = new OcServerApiEntity();
        entity.setId(7L);
        entity.setTypeName("player");
        entity.setHealth("10");
        entity.setShield("0");

        var snapshot = new OcServerEventBusService.OcServerDimensionSnapshot(11L,
                java.util.List.of(entity));

        assertEquals(11L, snapshot.tick());
        assertEquals(1, snapshot.entities().size());
        assertEquals(7L, snapshot.entities().get(0).getId());
    }


    // The endpoint answers entity rows then building rows as one OcInstanceView list; every
    // row of these tests is an entity.
    private OcServerApiEntity row(java.util.List<?> rows, int index) {
        return (OcServerApiEntity) rows.get(index);
    }
}
