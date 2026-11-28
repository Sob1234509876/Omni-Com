package io.github.sob1234509876.oc.server.dao.mongo;

import io.github.sob1234509876.oc.server.api.entity.OcApiEntity;
import io.github.sob1234509876.oc.server.api.entity.OcApiEntityDao;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Optional;

@Slf4j
@Data
@NoArgsConstructor
@RequiredArgsConstructor
@Repository
public class OcServerMongoEntityDao implements OcApiEntityDao {
    @NonNull
    private MongoTemplate mongoTemplate;

    @Override
    public <S extends OcApiEntity> @NonNull S save(@NonNull S entity) {
        return mongoTemplate.save(entity);
    }

    @Override
    public <S extends OcApiEntity> @NonNull Iterable<S> saveAll(@NonNull Iterable<S> entities) {
        for (var s : entities)
            save(s);

        return entities;
    }

    @Override
    public @NonNull Optional<OcApiEntity> findById(@NonNull Long s) {
        return Optional.ofNullable(mongoTemplate.findById(s, OcApiEntity.class));
    }

    @Override
    public boolean existsById(@NonNull Long s) {
        var query = Criteria.where(OcApiEntity.ID_FIELD)
                .is(s);

        return mongoTemplate.exists(new Query(query), OcApiEntity.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcApiEntity> findAll() {
        return mongoTemplate.findAll(OcApiEntity.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcApiEntity> findAllById(@NonNull Iterable<Long> strings) {
        var res = new LinkedList<OcApiEntity>();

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
        return mongoTemplate.count(new Query(), OcApiEntity.class);
    }

    @Override
    public void deleteById(@NonNull Long s) {
        var query = Criteria.where(OcApiEntity.ID_FIELD)
                .is(s);

        mongoTemplate.remove(new Query(query), OcApiEntity.class);
    }

    @Override
    public void delete(@NonNull OcApiEntity entity) {
        mongoTemplate.remove(entity);
    }

    @Override
    public void deleteAllById(@NonNull Iterable<? extends Long> strings) {
        for (var s : strings)
            deleteById(s);
    }

    @Override
    public void deleteAll(@NonNull Iterable<? extends OcApiEntity> entities) {
        for (var e : entities)
            delete(e);
    }

    @Override
    public void deleteAll() {
        mongoTemplate.remove(new Query(), OcApiEntity.class);
    }

    @Override
    public @NonNull List<OcApiEntity> findByDimensionIdOrderById(long dimensionId) {
        var query = new Query(Criteria.where(OcApiEntity.DIMENSION_ID_FIELD)
                .is(dimensionId));

        query.with(Sort.by(Sort.Direction.ASC, OcApiEntity.ID_FIELD));
        return mongoTemplate.find(query, OcApiEntity.class);
    }
}
