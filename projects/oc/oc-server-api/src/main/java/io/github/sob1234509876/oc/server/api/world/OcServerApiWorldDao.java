package io.github.sob1234509876.oc.server.api.world;

import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface OcServerApiWorldDao extends CrudRepository<OcServerApiWorld, String> {

    List<OcServerApiWorld> findBySeed(long seed);
}
