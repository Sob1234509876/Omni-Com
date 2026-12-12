package io.github.sob1234509876.oc.server.api.player;

import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface OcServerApiPlayerDao extends CrudRepository<OcServerApiPlayer, Long> {

    List<OcServerApiPlayer> findByCurrentDimensionId(long currentDimensionId);

    List<OcServerApiPlayer> findByJoinTimeAfter(long joinTime);
}
