package io.github.sob1234509876.oc.server.api.world;

import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface OcApiWorldDao extends CrudRepository<OcApiWorld, String> {

    List<OcApiWorld> findBySeed(long seed);
}
