package io.github.sob1234509876.oc.server.api.entity;

import java.util.List;

// The hand-written queries of OcServerApiEntityDao; see that interface for why they sit apart.
public interface OcServerApiEntityQueries {

    List<OcServerApiEntity> findByDimensionIdOrderById(long dimensionId);

    // The entity documents whose precise position falls inside the half open tile rectangle
    // [minX, maxX) x [minY, maxY) of one dimension — the chunk bounds query the chunk load
    // restore runs before it re-spawns the documents as live instances.
    List<OcServerApiEntity> findByDimensionIdAndXBetweenAndYBetween(long dimensionId,
            double minX, double maxX, double minY, double maxY);
}
