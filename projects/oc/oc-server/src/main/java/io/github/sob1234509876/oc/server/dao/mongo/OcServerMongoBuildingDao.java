package io.github.sob1234509876.oc.server.dao.mongo;

import io.github.sob1234509876.oc.server.api.entity.OcApiBuilding;
import io.github.sob1234509876.oc.server.api.entity.OcApiBuildingDao;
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
public class OcServerMongoBuildingDao implements OcApiBuildingDao {
    @NonNull
    private MongoTemplate mongoTemplate;

    @Override
    public <S extends OcApiBuilding> @NonNull S save(@NonNull S entity) {
        return mongoTemplate.save(entity);
    }

    @Override
    public <S extends OcApiBuilding> @NonNull Iterable<S> saveAll(@NonNull Iterable<S> entities) {
        for (var s : entities)
            save(s);

        return entities;
    }

    @Override
    public @NonNull Optional<OcApiBuilding> findById(@NonNull Long s) {
        return Optional.ofNullable(mongoTemplate.findById(s, OcApiBuilding.class));
    }

    @Override
    public boolean existsById(@NonNull Long s) {
        var query = Criteria.where(OcApiBuilding.ID_FIELD)
                .is(s);

        return mongoTemplate.exists(new Query(query), OcApiBuilding.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcApiBuilding> findAll() {
        return mongoTemplate.findAll(OcApiBuilding.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcApiBuilding> findAllById(@NonNull Iterable<Long> strings) {
        var res = new LinkedList<OcApiBuilding>();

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
        return mongoTemplate.count(new Query(), OcApiBuilding.class);
    }

    @Override
    public void deleteById(@NonNull Long s) {
        var query = Criteria.where(OcApiBuilding.ID_FIELD)
                .is(s);

        mongoTemplate.remove(new Query(query), OcApiBuilding.class);
    }

    @Override
    public void delete(@NonNull OcApiBuilding entity) {
        mongoTemplate.remove(entity);
    }

    @Override
    public void deleteAllById(@NonNull Iterable<? extends Long> strings) {
        for (var s : strings)
            deleteById(s);
    }

    @Override
    public void deleteAll(@NonNull Iterable<? extends OcApiBuilding> entities) {
        for (var e : entities)
            delete(e);
    }

    @Override
    public void deleteAll() {
        mongoTemplate.remove(new Query(), OcApiBuilding.class);
    }

    @Override
    public @NonNull List<OcApiBuilding> findByDimensionIdOrderById(long dimensionId) {
        var query = new Query(Criteria.where(OcApiBuilding.DIMENSION_ID_FIELD)
                .is(dimensionId));

        query.with(Sort.by(Sort.Direction.ASC, OcApiBuilding.ID_FIELD));
        return mongoTemplate.find(query, OcApiBuilding.class);
    }
}
