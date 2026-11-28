package io.github.sob1234509876.oc.server.api.command;

import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface OcApiCommandDao extends CrudRepository<OcApiCommand, Long> {

    List<OcApiCommand> findByPlayerIdOrderById(long playerId);
}
