package io.github.sob1234509876.oc.server.dao.mongo;

import io.github.sob1234509876.oc.server.api.world.OcServerApiWorld;
import io.github.sob1234509876.oc.server.api.world.OcServerApiWorldDao;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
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
public class OcServerMongoWorldDao implements OcServerApiWorldDao {
    @NonNull
    private MongoTemplate mongoTemplate;

    @Override
    public <S extends OcServerApiWorld> @NonNull S save(@NonNull S entity) {
        return mongoTemplate.save(entity);
    }

    @Override
    public <S extends OcServerApiWorld> @NonNull Iterable<S> saveAll(@NonNull Iterable<S> entities) {
        for (var s : entities)
            save(s);

        return entities;
    }

    @Override
    public @NonNull Optional<OcServerApiWorld> findById(@NonNull String s) {
        return Optional.ofNullable(mongoTemplate.findById(s, OcServerApiWorld.class));
    }

    @Override
    public boolean existsById(@NonNull String s) {
        var query = Criteria.where(OcServerApiWorld.ID_FIELD)
                .is(s);

        return mongoTemplate.exists(new Query(query), OcServerApiWorld.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcServerApiWorld> findAll() {
        return mongoTemplate.findAll(OcServerApiWorld.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcServerApiWorld> findAllById(@NonNull Iterable<String> strings) {
        var res = new LinkedList<OcServerApiWorld>();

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
        return mongoTemplate.count(new Query(), OcServerApiWorld.class);
    }

    @Override
    public void deleteById(@NonNull String s) {
        var query = Criteria.where(OcServerApiWorld.ID_FIELD)
                .is(s);

        mongoTemplate.remove(new Query(query), OcServerApiWorld.class);
    }

    @Override
    public void delete(@NonNull OcServerApiWorld entity) {
        mongoTemplate.remove(entity);
    }

    @Override
    public void deleteAllById(@NonNull Iterable<? extends String> strings) {
        for (var s : strings)
            deleteById(s);
    }

    @Override
    public void deleteAll(@NonNull Iterable<? extends OcServerApiWorld> entities) {
        for (var e : entities)
            delete(e);
    }

    @Override
    public void deleteAll() {
        mongoTemplate.remove(new Query(), OcServerApiWorld.class);
    }

    @Override
    public @NonNull List<OcServerApiWorld> findBySeed(long seed) {
        var query = Criteria.where(OcServerApiWorld.SEED_FIELD)
                .is(seed);

        return mongoTemplate.find(new Query(query), OcServerApiWorld.class);
    }
}
