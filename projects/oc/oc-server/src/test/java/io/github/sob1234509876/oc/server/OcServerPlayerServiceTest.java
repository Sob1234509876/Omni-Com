package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayer;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayerDao;
import io.github.sob1234509876.oc.server.service.OcServerEngineService;
import io.github.sob1234509876.oc.server.service.OcServerPlayerService;
import io.github.sob1234509876.osa.api.OsaApiUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The principal-to-player resolution plus the opening base hook: a first-sight id is lazily
// created with the base staged and the flag flipped, a known id is answered straight from the
// dao, every call offers the staging hook once (the engine side decides from actual evidence
// whether anything is missing), and a provisioned record back-fills its entity id from the
// engine's owner map exactly once.
class OcServerPlayerServiceTest {

    private OcServerApiPlayerDao dao;
    private OcServerEngineService engineService;
    private OcServerPlayerService service;

    @BeforeEach
    void wire() {
        dao = Mockito.mock(OcServerApiPlayerDao.class);
        engineService = Mockito.mock(OcServerEngineService.class);
        Mockito.when(dao.save(Mockito.any(OcServerApiPlayer.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        service = new OcServerPlayerService(dao, engineService);
    }

    private OsaApiUser me(long id) {
        var user = new OsaApiUser(List.of(), "", String.valueOf(id));
        user.setId(id);
        return user;
    }

    @Test
    @DisplayName("首次进入：懒建并保存，id 来自主体 username，开局基地已布置且标记翻转")
    void firstSightCreatesPlayerAndStagesOpeningBase() {
        Mockito.when(dao.findById(7L)).thenReturn(Optional.empty());

        var player = service.currentPlayer(me(7L));

        assertEquals(7L, player.getId());
        assertTrue(player.getJoinTime() > 0);
        assertTrue(player.isBaseSpawned(), "the flag flips in the same write as the creation");
        Mockito.verify(engineService).stageOpeningBase(player);
        Mockito.verify(dao).save(player);
    }

    @Test
    @DisplayName("老玩家但 baseSpawned=false：补布置开局基地并保存标记（存量文档兼容）")
    void legacyPlayerWithoutBaseGetsOne() {
        var known = new OcServerApiPlayer();
        known.setId(7L);
        known.setJoinTime(1L);
        Mockito.when(dao.findById(7L)).thenReturn(Optional.of(known));

        var player = service.currentPlayer(me(7L));

        assertTrue(player.isBaseSpawned());
        Mockito.verify(engineService).stageOpeningBase(known);
        Mockito.verify(dao).save(known);
    }

    @Test
    @DisplayName("已布置玩家且 entityId 缺失：从引擎属主表回填并持久化一次；仍会提供补布置钩子")
    void provisionedPlayerBackFillsItsEntityId() {
        var known = new OcServerApiPlayer();
        known.setId(7L);
        known.setJoinTime(1L);
        known.setBaseSpawned(true);
        Mockito.when(dao.findById(7L)).thenReturn(Optional.of(known));
        Mockito.when(engineService.ownedEntityIdOf(7L)).thenReturn(Long.valueOf(15L));

        var player = service.currentPlayer(me(7L));

        assertEquals(15L, player.getEntityId());
        Mockito.verify(dao).save(known);
        Mockito.verify(engineService).stageOpeningBase(known);
    }

    @Test
    @DisplayName("完全布置的玩家：不再保存；仍提供补布置钩子，由引擎侧证据决定跳过")
    void fullyProvisionedPlayerAnswersWithoutWrites() {
        var known = new OcServerApiPlayer();
        known.setId(7L);
        known.setJoinTime(1L);
        known.setBaseSpawned(true);
        known.setEntityId(15L);
        Mockito.when(dao.findById(7L)).thenReturn(Optional.of(known));

        var player = service.currentPlayer(me(7L));

        assertEquals(known, player);
        assertTrue(player.isBaseSpawned());
        assertEquals(15L, player.getEntityId());
        Mockito.verify(dao, Mockito.never()).save(Mockito.any(OcServerApiPlayer.class));
        Mockito.verify(engineService).stageOpeningBase(known);
    }

    @Test
    @DisplayName("档案 entityId 已过期（重启后指向别人的单位）：跟随引擎属主表里的现役角色并回写")
    void staleEntityIdFollowsTheLiveAvatar() {
        var known = new OcServerApiPlayer();
        known.setId(7L);
        known.setJoinTime(1L);
        known.setBaseSpawned(true);
        known.setEntityId(1L);
        Mockito.when(dao.findById(7L)).thenReturn(Optional.of(known));
        Mockito.when(engineService.ownedEntityIdOf(7L)).thenReturn(Long.valueOf(15L));

        var player = service.currentPlayer(me(7L));

        assertEquals(15L, player.getEntityId());
        Mockito.verify(dao).save(known);
    }

}
