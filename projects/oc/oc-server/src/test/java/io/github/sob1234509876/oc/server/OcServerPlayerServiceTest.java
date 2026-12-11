package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.server.api.player.OcApiPlayer;
import io.github.sob1234509876.oc.server.api.player.OcApiPlayerDao;
import io.github.sob1234509876.oc.server.service.OcServerPlayerService;
import io.github.sob1234509876.osa.api.OsaApiUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The principal-to-player resolution: a first-sight id is lazily created and saved, a known id is
// answered straight from the dao without a write.
class OcServerPlayerServiceTest {

    @Test
    @DisplayName("首次进入：findById 空 → 懒建并保存，id 来自主体 username")
    void firstSightLazilyCreatesAndSavesPlayer() {
        var dao = Mockito.mock(OcApiPlayerDao.class);
        Mockito.when(dao.findById(7L)).thenReturn(Optional.empty());
        Mockito.when(dao.save(Mockito.any(OcApiPlayer.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var service = new OcServerPlayerService(dao);

        var me = new OsaApiUser(List.of(), "", "7");
        me.setId(7L);

        var player = service.currentPlayer(me);

        assertEquals(7L, player.getId());
        assertTrue(player.getJoinTime() > 0);
        Mockito.verify(dao).save(Mockito.any(OcApiPlayer.class));
    }

    @Test
    @DisplayName("老玩家：findById 命中 → 直接返回，不再保存")
    void knownPlayerReturnsDaoRecordWithoutSave() {
        var dao = Mockito.mock(OcApiPlayerDao.class);
        var known = new OcApiPlayer();
        known.setId(7L);
        known.setJoinTime(1L);
        Mockito.when(dao.findById(7L)).thenReturn(Optional.of(known));
        var service = new OcServerPlayerService(dao);

        var me = new OsaApiUser(List.of(), "", "7");
        me.setId(7L);

        var player = service.currentPlayer(me);

        assertEquals(known, player);
        Mockito.verify(dao, Mockito.never()).save(Mockito.any(OcApiPlayer.class));
    }

}
