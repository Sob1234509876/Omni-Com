package io.github.sob1234509876.oc.server.api.entity;

import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface OcServerApiEntityDao extends CrudRepository<OcServerApiEntity, Long> {

    List<OcServerApiEntity> findByDimensionIdOrderById(long dimensionId);
}
