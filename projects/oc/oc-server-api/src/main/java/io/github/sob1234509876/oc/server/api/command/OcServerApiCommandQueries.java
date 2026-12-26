package io.github.sob1234509876.oc.server.api.command;

import java.util.List;

// The hand-written queries of OcServerApiCommandDao; see that interface for why they sit apart.
public interface OcServerApiCommandQueries {

    List<OcServerApiCommand> findByPlayerIdOrderById(long playerId);
}
