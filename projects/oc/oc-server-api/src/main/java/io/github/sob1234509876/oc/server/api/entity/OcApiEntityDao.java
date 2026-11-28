package io.github.sob1234509876.oc.server.api.entity;

import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface OcApiEntityDao extends CrudRepository<OcApiEntity, Long> {

    List<OcApiEntity> findByDimensionIdOrderById(long dimensionId);
}
