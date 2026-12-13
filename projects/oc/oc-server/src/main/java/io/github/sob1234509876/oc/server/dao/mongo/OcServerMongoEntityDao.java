package io.github.sob1234509876.oc.server.dao.mongo;

import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntity;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntityDao;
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
public class OcServerMongoEntityDao implements OcServerApiEntityDao {
    @NonNull
    private MongoTemplate mongoTemplate;

    @Override
    public <S extends OcServerApiEntity> @NonNull S save(@NonNull S entity) {
        return mongoTemplate.save(entity);
    }

    @Override
    public <S extends OcServerApiEntity> @NonNull Iterable<S> saveAll(@NonNull Iterable<S> entities) {
        for (var s : entities)
            save(s);

        return entities;
    }

    @Override
    public @NonNull Optional<OcServerApiEntity> findById(@NonNull Long s) {
        return Optional.ofNullable(mongoTemplate.findById(s, OcServerApiEntity.class));
    }

    @Override
    public boolean existsById(@NonNull Long s) {
        var query = Criteria.where(OcServerApiEntity.ID_FIELD)
                .is(s);

        return mongoTemplate.exists(new Query(query), OcServerApiEntity.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcServerApiEntity> findAll() {
        return mongoTemplate.findAll(OcServerApiEntity.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcServerApiEntity> findAllById(@NonNull Iterable<Long> strings) {
        var res = new LinkedList<OcServerApiEntity>();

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
        return mongoTemplate.count(new Query(), OcServerApiEntity.class);
    }

    @Override
    public void deleteById(@NonNull Long s) {
        var query = Criteria.where(OcServerApiEntity.ID_FIELD)
                .is(s);

        mongoTemplate.remove(new Query(query), OcServerApiEntity.class);
    }

    @Override
    public void delete(@NonNull OcServerApiEntity entity) {
        mongoTemplate.remove(entity);
    }

    @Override
    public void deleteAllById(@NonNull Iterable<? extends Long> strings) {
        for (var s : strings)
            deleteById(s);
    }

    @Override
    public void deleteAll(@NonNull Iterable<? extends OcServerApiEntity> entities) {
        for (var e : entities)
            delete(e);
    }

    @Override
    public void deleteAll() {
        mongoTemplate.remove(new Query(), OcServerApiEntity.class);
    }

    @Override
    public @NonNull List<OcServerApiEntity> findByDimensionIdOrderById(long dimensionId) {
        var query = new Query(Criteria.where(OcServerApiEntity.DIMENSION_ID_FIELD)
                .is(dimensionId));

        query.with(Sort.by(Sort.Direction.ASC, OcServerApiEntity.ID_FIELD));
        return mongoTemplate.find(query, OcServerApiEntity.class);
    }

    @Override
    public @NonNull List<OcServerApiEntity> findByDimensionIdAndXBetweenAndYBetween(long dimensionId,
            double minX, double maxX, double minY, double maxY) {
        var query = new Query(Criteria.where(OcServerApiEntity.DIMENSION_ID_FIELD)
                .is(dimensionId)
                .and(OcServerApiEntity.X_FIELD).gte(minX).lt(maxX)
                .and(OcServerApiEntity.Y_FIELD).gte(minY).lt(maxY));

        query.with(Sort.by(Sort.Direction.ASC, OcServerApiEntity.ID_FIELD));
        return mongoTemplate.find(query, OcServerApiEntity.class);
    }
}
