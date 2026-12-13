package io.github.sob1234509876.oc.server.api.entity;

import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface OcServerApiBuildingDao extends CrudRepository<OcServerApiBuilding, Long> {

    List<OcServerApiBuilding> findByDimensionIdOrderById(long dimensionId);

    // The building documents whose anchor tile falls inside the half open tile rectangle
    // [minX, maxX) x [minY, maxY) of one dimension — the chunk bounds query the chunk load
    // restore runs before it re-stands the documents as live instances.
    List<OcServerApiBuilding> findByDimensionIdAndXBetweenAndYBetween(long dimensionId,
            long minX, long maxX, long minY, long maxY);
}
