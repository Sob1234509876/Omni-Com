package io.github.sob1234509876.oc.server.api.player;

import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface OcApiPlayerDao extends CrudRepository<OcApiPlayer, Long> {

    List<OcApiPlayer> findByCurrentDimensionId(long currentDimensionId);

    List<OcApiPlayer> findByJoinTimeAfter(long joinTime);
}
