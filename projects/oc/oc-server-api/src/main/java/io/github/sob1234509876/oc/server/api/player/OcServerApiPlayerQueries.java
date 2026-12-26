package io.github.sob1234509876.oc.server.api.player;

import java.util.List;

// The hand-written queries of OcServerApiPlayerDao; see that interface for why they sit apart.
public interface OcServerApiPlayerQueries {

    List<OcServerApiPlayer> findByCurrentDimensionId(long currentDimensionId);
    List<OcServerApiPlayer> findByJoinTimeAfter(long joinTime);
}
