package io.github.sob1234509876.oc.server.api.world;

import java.util.List;

// The hand-written queries of OcServerApiWorldDao; see that interface for why they sit apart.
public interface OcServerApiWorldQueries {

    List<OcServerApiWorld> findBySeed(long seed);
}
