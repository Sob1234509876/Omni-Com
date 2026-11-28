package io.github.sob1234509876.oc.server.dao.mongo;

import io.github.sob1234509876.oc.server.api.world.OcApiWorld;
import io.github.sob1234509876.oc.server.api.world.OcApiWorldDao;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
public class OcServerMongoWorldDao implements OcApiWorldDao {
    @NonNull
    private MongoTemplate mongoTemplate;

    @Override
    public <S extends OcApiWorld> @NonNull S save(@NonNull S entity) {
        return mongoTemplate.save(entity);
    }

    @Override
    public <S extends OcApiWorld> @NonNull Iterable<S> saveAll(@NonNull Iterable<S> entities) {
        for (var s : entities)
            save(s);

        return entities;
    }

    @Override
    public @NonNull Optional<OcApiWorld> findById(@NonNull String s) {
        return Optional.ofNullable(mongoTemplate.findById(s, OcApiWorld.class));
    }

    @Override
    public boolean existsById(@NonNull String s) {
        var query = Criteria.where(OcApiWorld.ID_FIELD)
                .is(s);

        return mongoTemplate.exists(new Query(query), OcApiWorld.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcApiWorld> findAll() {
        return mongoTemplate.findAll(OcApiWorld.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcApiWorld> findAllById(@NonNull Iterable<String> strings) {
        var res = new LinkedList<OcApiWorld>();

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
        return mongoTemplate.count(new Query(), OcApiWorld.class);
    }

    @Override
    public void deleteById(@NonNull String s) {
        var query = Criteria.where(OcApiWorld.ID_FIELD)
                .is(s);

        mongoTemplate.remove(new Query(query), OcApiWorld.class);
    }

    @Override
    public void delete(@NonNull OcApiWorld entity) {
        mongoTemplate.remove(entity);
    }

    @Override
    public void deleteAllById(@NonNull Iterable<? extends String> strings) {
        for (var s : strings)
            deleteById(s);
    }

    @Override
    public void deleteAll(@NonNull Iterable<? extends OcApiWorld> entities) {
        for (var e : entities)
            delete(e);
    }

    @Override
    public void deleteAll() {
        mongoTemplate.remove(new Query(), OcApiWorld.class);
    }

    @Override
    public @NonNull List<OcApiWorld> findBySeed(long seed) {
        var query = Criteria.where(OcApiWorld.SEED_FIELD)
                .is(seed);

        return mongoTemplate.find(new Query(query), OcApiWorld.class);
    }
}
