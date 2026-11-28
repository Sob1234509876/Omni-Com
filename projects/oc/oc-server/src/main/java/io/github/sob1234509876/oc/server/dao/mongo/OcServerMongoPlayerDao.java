package io.github.sob1234509876.oc.server.dao.mongo;

import io.github.sob1234509876.oc.server.api.player.OcApiPlayer;
import io.github.sob1234509876.oc.server.api.player.OcApiPlayerDao;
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
public class OcServerMongoPlayerDao implements OcApiPlayerDao {
    @NonNull
    private MongoTemplate mongoTemplate;

    @Override
    public <S extends OcApiPlayer> @NonNull S save(@NonNull S entity) {
        return mongoTemplate.save(entity);
    }

    @Override
    public <S extends OcApiPlayer> @NonNull Iterable<S> saveAll(@NonNull Iterable<S> entities) {
        for (var s : entities)
            save(s);

        return entities;
    }

    @Override
    public @NonNull Optional<OcApiPlayer> findById(@NonNull Long s) {
        return Optional.ofNullable(mongoTemplate.findById(s, OcApiPlayer.class));
    }

    @Override
    public boolean existsById(@NonNull Long s) {
        var query = Criteria.where(OcApiPlayer.ID_FIELD)
                .is(s);

        return mongoTemplate.exists(new Query(query), OcApiPlayer.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcApiPlayer> findAll() {
        return mongoTemplate.findAll(OcApiPlayer.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcApiPlayer> findAllById(@NonNull Iterable<Long> strings) {
        var res = new LinkedList<OcApiPlayer>();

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
        return mongoTemplate.count(new Query(), OcApiPlayer.class);
    }

    @Override
    public void deleteById(@NonNull Long s) {
        var query = Criteria.where(OcApiPlayer.ID_FIELD)
                .is(s);

        mongoTemplate.remove(new Query(query), OcApiPlayer.class);
    }

    @Override
    public void delete(@NonNull OcApiPlayer entity) {
        mongoTemplate.remove(entity);
    }

    @Override
    public void deleteAllById(@NonNull Iterable<? extends Long> strings) {
        for (var s : strings)
            deleteById(s);
    }

    @Override
    public void deleteAll(@NonNull Iterable<? extends OcApiPlayer> entities) {
        for (var e : entities)
            delete(e);
    }

    @Override
    public void deleteAll() {
        mongoTemplate.remove(new Query(), OcApiPlayer.class);
    }

    @Override
    public @NonNull List<OcApiPlayer> findByCurrentDimensionId(long currentDimensionId) {
        var query = Criteria.where(OcApiPlayer.CURRENT_DIMENSION_ID_FIELD)
                .is(currentDimensionId);

        return mongoTemplate.find(new Query(query), OcApiPlayer.class);
    }

    @Override
    public @NonNull List<OcApiPlayer> findByJoinTimeAfter(long joinTime) {
        var query = Criteria.where(OcApiPlayer.JOIN_TIME_FIELD)
                .gt(joinTime);

        return mongoTemplate.find(new Query(query), OcApiPlayer.class);
    }
}
