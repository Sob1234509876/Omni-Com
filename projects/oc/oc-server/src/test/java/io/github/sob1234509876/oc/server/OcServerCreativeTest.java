package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayer;
import io.github.sob1234509876.oc.server.api.world.OcServerApiChunkMeta;
import io.github.sob1234509876.oc.server.dao.ftp.OcServerFtpChunkDao;
import io.github.sob1234509876.oc.server.service.OcServerCreativeService;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import io.github.sob1234509876.oc.server.service.OcServerPlayerService;
import io.github.sob1234509876.osa.api.OsaApiUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// The creative mode surface. The switch is the player document's hand-edited creative boolean —
// no endpoint flips it — so the tests drive the switch exactly the way a user would (write the
// field, then let the next reconciliation/grounding bring the avatar in line) and exercise the
// four actions (give, build, spawn, kill) over the real staged-task hand-off: the blocking call
// runs on a caller thread while the test thread drives tickOnce, which is the production shape
// (REST thread stages and waits, tick thread mutates).
class OcServerCreativeTest {

    private static final String CREATIVE_KEY = OcServerEngineService.CREATIVE_PLAYER_ENTITY_KEY;
    private static final String PLAYER_KEY = OcServerEngineService.PLAYER_ENTITY_KEY;

    // One wired rig: the fixture plus the player record (avatar spawned and claimed), the
    // principal and the two services the endpoints use.
    private record Rig(OcServerTestSupport.Fixture fx, OcServerApiPlayer record, OsaApiUser me,
            OcServerPlayerService playerService, OcServerCreativeService service) {
    }

    private static OsaApiUser me(long id) {
        var user = new OsaApiUser(List.of(), "", String.valueOf(id));
        user.setId(id);
        return user;
    }

    // A rig with a live NORMAL avatar claimed for the record; the record carries the requested
    // creative flag (the hand-edited database state).
    private static Rig rig(boolean creative) {
        var fx = OcServerTestSupport.fixture();
        var avatar = fx.spawnPlayer(2, 2);

        var record = new OcServerApiPlayer();
        record.setId(OcServerTestSupport.PLAYER);
        record.setBaseSpawned(true);
        record.setEntityId(OcServerEngineService.apiId(avatar.getId()));
        record.setCreative(creative);
        fx.playerDao.save(record);

        var playerService = new OcServerPlayerService(fx.playerDao, fx.engineService);
        var service = new OcServerCreativeService(fx.engineService);
        return new Rig(fx, record, me(OcServerTestSupport.PLAYER), playerService, service);
    }

    // Drives the tick loop until the player owns a live avatar (the grounding handshake may
    // park one tick on the site chunk load), or the cap runs out.
    private static void tickUntilAvatarLive(OcServerTestSupport.Fixture fx, long playerId) {
        for (int i = 0; i < 40 && fx.engineService.ownedEntityIdOf(playerId) == null; i++) {
            fx.engineService.tickOnce();
        }
        assertNotNull(fx.engineService.ownedEntityIdOf(playerId),
                "the grounding handshake produced a live avatar");
    }

    // Runs one blocking service call on its own thread (the REST-like side) while the test
    // thread drives tickOnce — the staged body runs inside a tick's task drain, exactly the
    // production hand-off.
    private static <T> T withTicks(OcServerTestSupport.Fixture fx, Supplier<T> call)
            throws Exception {
        var done = new AtomicReference<T>();
        var error = new AtomicReference<Throwable>();
        var caller = new Thread(() -> {
            try {
                done.set(call.get());
            } catch (Throwable t) {
                error.set(t);
            }
        }, "rest-like-caller");
        caller.start();

        long deadline = System.currentTimeMillis() + 30_000;
        while (caller.isAlive() && System.currentTimeMillis() < deadline) {
            fx.engineService.tickOnce();
        }
        caller.join(5_000);

        if (error.get() != null) {
            throw error.get() instanceof Exception e
                    ? e : new IllegalStateException(error.get());
        }
        return done.get();
    }

    // Every avatar-type body standing in the loaded world (the grounding site is deterministic
    // but arbitrary, so the walk covers all loaded chunks).
    private static List<OcEngineEntityInstance> avatarBodies(OcServerTestSupport.Fixture fx) {
        var out = new java.util.ArrayList<OcEngineEntityInstance>();
        for (var raw : fx.engine.dimensions().get(0).getLoadedChunks()) {
            if (!(raw instanceof OcEngineChunk chunk)) {
                continue;
            }
            for (var instance : OcEngineChunkAccess.entitiesIn(chunk)) {
                var key = instance.getType().getNameKey();
                if (key.equals(PLAYER_KEY) || key.equals(CREATIVE_KEY)) {
                    out.add(instance);
                }
            }
        }
        return out;
    }

    @Test
    @DisplayName("数据库 creative=true → 下一次对账把化身换成创造玩家：同位同主，记录 entityId 跟随")
    void handEditedCreativeFieldSwapsTheAvatarIntoCreativeMode() {
        var rig = rig(true);

        // The login path stages the reconciliation (gate (a) sees a live avatar of the wrong
        // type); one tick runs the staged swap.
        rig.playerService().currentPlayer(rig.me());
        rig.fx().engineService.tickOnce();
        tickUntilAvatarLive(rig.fx(), OcServerTestSupport.PLAYER);
        rig.playerService().currentPlayer(rig.me());

        var newAvatarId = rig.fx().engineService.ownedEntityIdOf(OcServerTestSupport.PLAYER);
        assertNotNull(newAvatarId);
        assertTrue(rig.fx().engineService.isCreativeAvatar(OcServerTestSupport.PLAYER),
                "the live avatar carries the creative type");

        // Ownership moved wholesale to the new body: the old claim gone, the new entity and its
        // bag claimed for the same player.
        assertEquals(OcServerTestSupport.PLAYER,
                rig.fx().engineService.getEntityOwners().get(newAvatarId));
        var bodies = avatarBodies(rig.fx());
        assertEquals(1, bodies.size(), "exactly one avatar body stands");
        assertEquals(CREATIVE_KEY, bodies.get(0).getType().getNameKey());
        assertEquals(2.5d, bodies.get(0).getLocation().getX(), 0d, "the tile position rides over");
        assertEquals(2.5d, bodies.get(0).getLocation().getY(), 0d);
        var bagId = OcServerEngineService.apiId(bodies.get(0).getInventories().get(0).getId());
        assertEquals(OcServerTestSupport.PLAYER,
                rig.fx().engineService.getInventoryOwners().get(bagId),
                "the creative bag is claimed for the player");

        // The record follows the new body (the live claim outranks the persisted id).
        assertEquals(newAvatarId, rig.record().getEntityId());

        // The read endpoint answers the new state.
        var body = rig.service().status(rig.record()).getBody();
        assertNotNull(body);
        assertEquals(Boolean.TRUE, body.get("enabled"));
        assertEquals(newAvatarId, ((Number) body.get("entityId")).longValue());
    }

    @Test
    @DisplayName("字段改回 false → 下一次对账换回普通玩家，属主不变")
    void flippingTheFieldBackSwapsBackToTheNormalBody() {
        var rig = rig(true);
        rig.playerService().currentPlayer(rig.me());
        rig.fx().engineService.tickOnce();
        tickUntilAvatarLive(rig.fx(), OcServerTestSupport.PLAYER);
        var creativeId = rig.fx().engineService.ownedEntityIdOf(OcServerTestSupport.PLAYER);
        assertEquals(OcServerTestSupport.PLAYER,
                rig.fx().engineService.getEntityOwners().get(creativeId));

        // The user flips the database field back; the next reconciliation swaps to normal.
        rig.record().setCreative(false);
        rig.fx().playerDao.save(rig.record());
        rig.playerService().currentPlayer(rig.me());
        rig.fx().engineService.tickOnce();
        tickUntilAvatarLive(rig.fx(), OcServerTestSupport.PLAYER);
        rig.playerService().currentPlayer(rig.me());

        var normalId = rig.fx().engineService.ownedEntityIdOf(OcServerTestSupport.PLAYER);
        assertNotEquals(creativeId, normalId, "a new body replaced the creative one");
        assertTrue(!rig.fx().engineService.isCreativeAvatar(OcServerTestSupport.PLAYER),
                "the live avatar is the normal player type again");
        assertEquals(OcServerTestSupport.PLAYER,
                rig.fx().engineService.getEntityOwners().get(normalId),
                "the swapped-back body keeps the owner");
        assertEquals(1, avatarBodies(rig.fx()).size());
        assertEquals(PLAYER_KEY, avatarBodies(rig.fx()).get(0).getType().getNameKey());
        assertEquals(normalId, rig.record().getEntityId());
    }

    @Test
    @DisplayName("fresh 登录且 creative=true：开局落地直接铸出创造玩家身体")
    void groundingMintsTheCreativeBodyWhenTheFieldSaysSo() {
        var fx = OcServerTestSupport.fixture();

        var record = new OcServerApiPlayer();
        record.setId(OcServerTestSupport.PLAYER + 1);
        record.setCreative(true);
        fx.playerDao.save(record);

        var playerService = new OcServerPlayerService(fx.playerDao, fx.engineService);
        playerService.currentPlayer(me(OcServerTestSupport.PLAYER + 1));
        tickUntilAvatarLive(fx, OcServerTestSupport.PLAYER + 1);

        var avatarId = fx.engineService.ownedEntityIdOf(OcServerTestSupport.PLAYER + 1);
        assertTrue(fx.engineService.isCreativeAvatar(OcServerTestSupport.PLAYER + 1),
                "the fresh grounding minted the creative body, no swap needed");
        assertEquals(OcServerTestSupport.PLAYER + 1,
                fx.engineService.getEntityOwners().get(avatarId));
    }

    @Test
    @DisplayName("give：合并入库并报告结果总量；两次叠加")
    void giveInsertsAndReportsTheTotal() throws Exception {
        var rig = rig(true);
        rig.playerService().currentPlayer(rig.me());
        rig.fx().engineService.tickOnce();
        tickUntilAvatarLive(rig.fx(), OcServerTestSupport.PLAYER);

        var first = withTicks(rig.fx(), () -> rig.service().give(rig.record(),
                "oc.engine.item.iron-ore", "10").getBody());
        assertNotNull(first);
        assertEquals("10", first.get("amount"));
        assertEquals("oc.engine.item.iron-ore", first.get("itemName"));
        var entityId = ((Number) first.get("entityId")).longValue();
        var inventoryId = ((Number) first.get("inventoryId")).longValue();
        assertEquals(rig.fx().engineService.ownedEntityIdOf(OcServerTestSupport.PLAYER), entityId,
                "the give answers the avatar's id");
        assertEquals(OcServerTestSupport.PLAYER,
                rig.fx().engineService.getInventoryOwners().get(inventoryId));

        var second = withTicks(rig.fx(), () -> rig.service().give(rig.record(),
                "oc.engine.item.iron-ore", "5").getBody());
        assertEquals("15", second.get("amount"), "the stacks merge, the total reports");
    }

    @Test
    @DisplayName("创造关闭（字段 false 且化身普通）时 give 拒绝 400 creative mode is off")
    void giveRefusesWithCreativeOff() {
        var rig = rig(false);

        var response = rig.service().give(rig.record(), "oc.engine.item.iron-ore", "1");

        assertEquals(400, response.getStatusCode().value());
        assertEquals("creative mode is off", response.getHeaders().getFirst("description"));
        assertNull(response.getBody());
    }

    @Test
    @DisplayName("give：未注册物品名 404，非法数量 400")
    void giveValidatesThePayload() {
        var rig = rig(true);

        assertEquals(404, rig.service().give(rig.record(), "no-such-item", "1")
                .getStatusCode().value());
        assertEquals(400, rig.service().give(rig.record(), "oc.engine.item.iron-ore", "0")
                .getStatusCode().value());
        assertEquals(400, rig.service().give(rig.record(), "oc.engine.item.iron-ore", "-3")
                .getStatusCode().value());
        assertEquals(400, rig.service().give(rig.record(), "oc.engine.item.iron-ore", "many")
                .getStatusCode().value());
    }

    @Test
    @DisplayName("build：放置成品建筑并按完成建造的簿记归属；同址重建被站点否决 400")
    void buildStandsAndClaimsThenRefusesAnOccupiedSite() throws Exception {
        var rig = rig(true);
        rig.playerService().currentPlayer(rig.me());
        rig.fx().engineService.tickOnce();
        tickUntilAvatarLive(rig.fx(), OcServerTestSupport.PLAYER);

        var body = withTicks(rig.fx(), () -> rig.service().build(rig.record(),
                "oc.engine.building.warehouse", 0L, 10, 10).getBody());
        assertNotNull(body);
        long buildingId = ((Number) body.get("id")).longValue();
        assertEquals(10, ((Number) body.get("x")).intValue());
        assertEquals(10, ((Number) body.get("y")).intValue());

        var dimension = rig.fx().engine.dimensions().get(0);
        var standing = OcEngineChunkAccess.buildingsIn(dimension.loadChunk(0, 0)).stream()
                .filter(building -> OcServerEngineService.apiId(building.getId()) == buildingId)
                .findFirst().orElseThrow(() -> new AssertionError("the building did not stand"));
        assertEquals("oc.engine.building.warehouse", standing.getType().getNameKey());
        assertEquals(OcServerTestSupport.PLAYER,
                rig.fx().engineService.getBuildingOwners().get(buildingId),
                "the finished-build claim bookkeeping owns the building for the caller");

        // The same site now overlaps a standing body: the BUILD verdict refuses with its reason.
        var blocked = withTicks(rig.fx(), () -> rig.service().build(rig.record(),
                "oc.engine.building.warehouse", 0L, 10, 10));
        assertEquals(400, blocked.getStatusCode().value());
        assertTrue(String.valueOf(blocked.getHeaders().getFirst("description"))
                        .contains("cannot build oc.engine.building.warehouse at (10, 10)"),
                "the refusal carries the site verdict, got "
                        + blocked.getHeaders().getFirst("description"));
    }

    @Test
    @DisplayName("build：未加载区块的地址拒绝 400；未注册建筑名 404")
    void buildRefusesUnloadedChunksAndUnknownTypes() throws Exception {
        var rig = rig(true);
        rig.playerService().currentPlayer(rig.me());
        rig.fx().engineService.tickOnce();
        tickUntilAvatarLive(rig.fx(), OcServerTestSupport.PLAYER);

        var farAway = withTicks(rig.fx(), () -> rig.service().build(rig.record(),
                "oc.engine.building.warehouse", 0L, 6400, 6400));
        assertEquals(400, farAway.getStatusCode().value());
        assertTrue(String.valueOf(farAway.getHeaders().getFirst("description")).contains("not loaded"));

        assertEquals(404, rig.service().build(rig.record(), "no-such-building", 0L, 1, 1)
                .getStatusCode().value());
    }

    @Test
    @DisplayName("spawn：玩家类型与未知类型拒绝；计数越界拒绝")
    void spawnValidatesThePayload() {
        var rig = rig(true);

        assertEquals(404, rig.service().spawn(rig.record(), "no-such-entity", 0L, 1, 1, null)
                .getStatusCode().value());
        assertEquals(400, rig.service().spawn(rig.record(), PLAYER_KEY, 0L, 1, 1, null)
                .getStatusCode().value());
        assertEquals(400, rig.service().spawn(rig.record(), CREATIVE_KEY, 0L, 1, 1, null)
                .getStatusCode().value());
        assertEquals(400, rig.service().spawn(rig.record(),
                OcServerTestContent.HAULER_ENTITY_KEY, 0L, 1, 1, 65).getStatusCode().value());
        assertEquals(400, rig.service().spawn(rig.record(),
                OcServerTestContent.HAULER_ENTITY_KEY, 0L, 1, 1, 0).getStatusCode().value());
    }

    @Test
    @DisplayName("spawn：邻域铺开、逐个认领，全部属主为调用者")
    void spawnPlacesOwnedBodies() throws Exception {
        var rig = rig(true);
        rig.playerService().currentPlayer(rig.me());
        rig.fx().engineService.tickOnce();
        tickUntilAvatarLive(rig.fx(), OcServerTestSupport.PLAYER);

        var body = withTicks(rig.fx(), () -> rig.service().spawn(rig.record(),
                OcServerTestContent.HAULER_ENTITY_KEY, 0L, 5, 5, 2).getBody());
        assertNotNull(body);
        var ids = (java.util.List<?>) body.get("entityIds");
        assertEquals(2, ids.size(), "both bodies placed");

        for (var id : ids) {
            assertEquals(OcServerTestSupport.PLAYER,
                    rig.fx().engineService.getEntityOwners().get(((Number) id).longValue()),
                    "each spawned body is owned by the caller");
        }
    }

    @Test
    @DisplayName("kill：坐标处身体移除（与战斗死亡同路径）")
    void killRemovesTheBodyAtTheCoordinates() throws Exception {
        var rig = rig(true);
        rig.playerService().currentPlayer(rig.me());
        rig.fx().engineService.tickOnce();
        tickUntilAvatarLive(rig.fx(), OcServerTestSupport.PLAYER);

        // An unclaimed bystander at (5, 5): the kill acts on whatever stands there.
        var haulerType = (OcEngineEntity) rig.fx().engine.registryOf(OcEngineApiEntity.class)
                .get(OcServerTestContent.HAULER_ENTITY_KEY);
        var hauler = OcEngineInstances.spawn(rig.fx().engine, haulerType,
                rig.fx().engine.dimensions().get(0), 5, 5);
        long haulerId = OcServerEngineService.apiId(hauler.getId());

        var body = withTicks(rig.fx(), () -> rig.service().kill(rig.record(), 0L, 5.4, 5.4)
                .getBody());
        assertNotNull(body);
        assertEquals(haulerId, ((Number) body.get("id")).longValue(),
                "the answer is the submit-time target id");

        final boolean[] gone = {false};
        for (int i = 0; i < 10 && !gone[0]; i++) {
            rig.fx().engineService.tickOnce();
            gone[0] = OcEngineChunkAccess.entitiesIn(rig.fx().engine.dimensions().get(0)
                    .loadChunk(0, 0)).stream().noneMatch(instance ->
                    OcServerEngineService.apiId(instance.getId()) == haulerId);
        }
        assertTrue(gone[0], "the combat-system kill removed the body from the world");
    }

    @Test
    @DisplayName("kill：空坐标 404；玩家化身（两种类型）拒绝 400")
    void killValidatesTheTarget() {
        var rig = rig(true);

        assertEquals(404, rig.service().kill(rig.record(), 0L, 500.5, 500.5)
                .getStatusCode().value());
        assertEquals("no target at (500.5, 500.5)",
                rig.service().kill(rig.record(), 0L, 500.5, 500.5)
                        .getHeaders().getFirst("description"));

        // The avatar stands at (2.5, 2.5): refused whatever type it carries.
        assertEquals(400, rig.service().kill(rig.record(), 0L, 2.5, 2.5)
                .getStatusCode().value());
    }

    @Test
    @DisplayName("kill：创造关闭（字段 false 且化身普通）时拒绝 400")
    void killRefusesWithCreativeOff() throws Exception {
        var rig = rig(false);
        var haulerType = (OcEngineEntity) rig.fx().engine.registryOf(OcEngineApiEntity.class)
                .get(OcServerTestContent.HAULER_ENTITY_KEY);
        OcEngineInstances.spawn(rig.fx().engine, haulerType,
                rig.fx().engine.dimensions().get(0), 5, 5);

        var response = withTicks(rig.fx(), () -> rig.service().kill(rig.record(), 0L, 5.4, 5.4));
        assertEquals(400, response.getStatusCode().value());
        assertEquals("creative mode is off", response.getHeaders().getFirst("description"));
    }

    @Test
    @DisplayName("不存在任何切换创造模式的端点：POST /private/oc/creative/toggle 为 404")
    void noEndpointSwitchesCreativeMode() throws Exception {
        var fx = OcServerTestSupport.fixture();
        var controller = new io.github.sob1234509876.oc.server.controller.OcServerCreativeController(
                new OcServerCreativeService(fx.engineService),
                new OcServerPlayerService(fx.playerDao, fx.engineService));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        mockMvc.perform(post("/private/oc/creative/toggle")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("重启语义：持久化创造化身文档被跳过不再站立，重新落地按字段再铸创造身体并消费旧文档")
    void aPersistedCreativeBodyIsSkippedByRestoreAndReGroundedByTheField() {
        // The chunk reload goes through the FTP archive edge, which the bare fixture dao cannot
        // answer — the restart test's in-memory chunk store stands in for it.
        var files = new java.util.LinkedHashMap<String, OcServerFtpChunkDao.OcServerArchivedChunk>();
        var memoryChunkDao = new OcServerFtpChunkDao() {

            @Override
            public void save(OcServerApiChunkMeta meta, byte[] tiles) {
                files.put(meta.getDimensionId() + "/" + meta.getX() + "_" + meta.getY(),
                        new OcServerFtpChunkDao.OcServerArchivedChunk(tiles, meta.getSeed(),
                                meta.getGeneration()));
            }

            @Override
            public java.util.Optional<OcServerFtpChunkDao.OcServerArchivedChunk> find(
                    OcServerApiChunkMeta meta) {
                return java.util.Optional.ofNullable(files.get(
                        meta.getDimensionId() + "/" + meta.getX() + "_" + meta.getY()));
            }

            @Override
            public boolean exists(OcServerApiChunkMeta meta) {
                return files.containsKey(
                        meta.getDimensionId() + "/" + meta.getX() + "_" + meta.getY());
            }
        };
        var fx = OcServerTestSupport.archiveFixture(memoryChunkDao);
        var record = new OcServerApiPlayer();
        record.setId(OcServerTestSupport.PLAYER);
        record.setCreative(true);
        fx.playerDao.save(record);

        var playerService = new OcServerPlayerService(fx.playerDao, fx.engineService);
        playerService.currentPlayer(me(OcServerTestSupport.PLAYER));
        tickUntilAvatarLive(fx, OcServerTestSupport.PLAYER);
        // The login loop syncs the record to the live body (the persisted avatar id the next
        // grounding consumes) — without it the record never names the body, the crash window
        // between a spawn and its record save.
        playerService.currentPlayer(me(OcServerTestSupport.PLAYER));

        long firstDocId = fx.engineService.ownedEntityIdOf(OcServerTestSupport.PLAYER);
        fx.dirtyTracker.afterTick(fx.engine);
        fx.engineService.saveOnce();
        assertTrue(fx.entityDao.entities.containsKey(firstDocId),
                "the creative avatar's document was persisted");

        // The restart: the body leaves the world silently (chunk eviction / server stop — no
        // removal key, the document stays), then its chunk comes back. The persisted creative
        // document must NOT re-stand a body (avatar docs are the grounding's responsibility),
        // and the next grounding mints a fresh creative body under the same flag — consuming
        // the stale document.
        var dimension = fx.engine.dimensions().get(0);
        var body = avatarBodies(fx).get(0);
        long tileX = (long) Math.floor(body.getLocation().getX());
        long tileY = (long) Math.floor(body.getLocation().getY());
        long chunkX = Math.floorDiv(tileX, 64);
        long chunkY = Math.floorDiv(tileY, 64);
        var ownChunk = dimension.loadChunk(chunkX, chunkY);
        ownChunk.getEntities().remove(body);
        body.setChunk(null);
        dimension.unloadChunk(chunkX, chunkY);
        fx.engineService.chunkView(0L, chunkX, chunkY);
        fx.engine.tick();

        int restoredCreative = OcEngineChunkAccess.entitiesIn(dimension.loadChunk(chunkX, chunkY))
                .stream()
                .mapToInt(instance -> instance.getType().getNameKey().equals(CREATIVE_KEY) ? 1 : 0)
                .sum();
        assertEquals(0, restoredCreative,
                "the restore path never re-stands a persisted avatar document");

        // The login path re-grounds per the flag: a fresh creative body, the stale doc consumed.
        playerService.currentPlayer(me(OcServerTestSupport.PLAYER));
        tickUntilAvatarLive(fx, OcServerTestSupport.PLAYER);
        playerService.currentPlayer(me(OcServerTestSupport.PLAYER));

        var secondId = fx.engineService.ownedEntityIdOf(OcServerTestSupport.PLAYER);
        assertNotEquals(firstDocId, secondId, "the re-grounding minted a fresh body");
        assertTrue(fx.engineService.isCreativeAvatar(OcServerTestSupport.PLAYER),
                "the fresh body carries the creative type again");
        assertEquals(1, avatarBodies(fx).size());

        // The save pipeline closes the consumption: the replacement doc exists, the stale doc
        // is deleted (the orphaned-doc growth regression).
        fx.dirtyTracker.afterTick(fx.engine);
        fx.engineService.saveOnce();
        fx.engineService.saveOnce();
        assertTrue(fx.entityDao.entities.containsKey(secondId), "the replacement doc landed");
        assertTrue(!fx.entityDao.entities.containsKey(firstDocId),
                "the stale creative document was consumed");
    }

}
