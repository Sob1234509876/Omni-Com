package io.github.sob1234509876.oc.server.dao.mongo;

import io.github.sob1234509876.oc.server.api.entity.OcServerApiBuilding;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiBuildingDao;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Optional;

@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerMongoBuildingDao implements OcServerApiBuildingDao {
    @NonNull
    private MongoTemplate mongoTemplate;

    @Override
    public <S extends OcServerApiBuilding> @NonNull S save(@NonNull S entity) {
        return mongoTemplate.save(entity);
    }

    @Override
    public <S extends OcServerApiBuilding> @NonNull Iterable<S> saveAll(@NonNull Iterable<S> entities) {
        for (var s : entities)
            save(s);

        return entities;
    }

    @Override
    public @NonNull Optional<OcServerApiBuilding> findById(@NonNull Long s) {
        return Optional.ofNullable(mongoTemplate.findById(s, OcServerApiBuilding.class));
    }

    @Override
    public boolean existsById(@NonNull Long s) {
        var query = Criteria.where(OcServerApiBuilding.ID_FIELD)
                .is(s);

        return mongoTemplate.exists(new Query(query), OcServerApiBuilding.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcServerApiBuilding> findAll() {
        return mongoTemplate.findAll(OcServerApiBuilding.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcServerApiBuilding> findAllById(@NonNull Iterable<Long> strings) {
        var res = new LinkedList<OcServerApiBuilding>();

        for (var s : strings) {
            var r = findById(s);

            if (r.isEmpty())
                return Collections.emptyList();

            res.add(r.get());
        }

        return Collections.unmodifiableList(res);
    }

    @Override
    public long count() {
        return mongoTemplate.count(new Query(), OcServerApiBuilding.class);
    }

    @Override
    public void deleteById(@NonNull Long s) {
        var query = Criteria.where(OcServerApiBuilding.ID_FIELD)
                .is(s);

        mongoTemplate.remove(new Query(query), OcServerApiBuilding.class);
    }

    @Override
    public void delete(@NonNull OcServerApiBuilding entity) {
        mongoTemplate.remove(entity);
    }

    @Override
    public void deleteAllById(@NonNull Iterable<? extends Long> strings) {
        for (var s : strings)
            deleteById(s);
    }

    @Override
    public void deleteAll(@NonNull Iterable<? extends OcServerApiBuilding> entities) {
        for (var e : entities)
            delete(e);
    }

    @Override
    public void deleteAll() {
        mongoTemplate.remove(new Query(), OcServerApiBuilding.class);
    }

    @Override
    public @NonNull List<OcServerApiBuilding> findByDimensionIdOrderById(long dimensionId) {
        var query = new Query(Criteria.where(OcServerApiBuilding.DIMENSION_ID_FIELD)
                .is(dimensionId));

        query.with(Sort.by(Sort.Direction.ASC, OcServerApiBuilding.ID_FIELD));
        return mongoTemplate.find(query, OcServerApiBuilding.class);
    }

    @Override
    public @NonNull List<OcServerApiBuilding> findByDimensionIdAndXBetweenAndYBetween(long dimensionId,
            long minX, long maxX, long minY, long maxY) {
        var query = new Query(Criteria.where(OcServerApiBuilding.DIMENSION_ID_FIELD)
                .is(dimensionId)
                .and(OcServerApiBuilding.X_FIELD).gte(minX).lt(maxX)
                .and(OcServerApiBuilding.Y_FIELD).gte(minY).lt(maxY));

        query.with(Sort.by(Sort.Direction.ASC, OcServerApiBuilding.ID_FIELD));
        return mongoTemplate.find(query, OcServerApiBuilding.class);
    }
}
