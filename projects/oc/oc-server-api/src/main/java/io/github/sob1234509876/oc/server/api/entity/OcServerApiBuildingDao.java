package io.github.sob1234509876.oc.server.api.entity;

import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface OcServerApiBuildingDao extends CrudRepository<OcServerApiBuilding, Long> {

    List<OcServerApiBuilding> findByDimensionIdOrderById(long dimensionId);
}
