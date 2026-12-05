package io.github.sob1234509876.oc.server.api.entity;

import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface OcApiBuildingDao extends CrudRepository<OcApiBuilding, Long> {

    List<OcApiBuilding> findByDimensionIdOrderById(long dimensionId);
}
