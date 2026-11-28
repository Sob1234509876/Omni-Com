package io.github.sob1234509876.oc.server.dao.mongo;

import io.github.sob1234509876.oc.server.api.command.OcApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcApiCommandDao;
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
public class OcServerMongoCommandDao implements OcApiCommandDao {
    @NonNull
    private MongoTemplate mongoTemplate;

    @Override
    public <S extends OcApiCommand> @NonNull S save(@NonNull S entity) {
        return mongoTemplate.save(entity);
    }

    @Override
    public <S extends OcApiCommand> @NonNull Iterable<S> saveAll(@NonNull Iterable<S> entities) {
        for (var s : entities)
            save(s);

        return entities;
    }

    @Override
    public @NonNull Optional<OcApiCommand> findById(@NonNull Long s) {
        return Optional.ofNullable(mongoTemplate.findById(s, OcApiCommand.class));
    }

    @Override
    public boolean existsById(@NonNull Long s) {
        var query = Criteria.where(OcApiCommand.ID_FIELD)
                .is(s);

        return mongoTemplate.exists(new Query(query), OcApiCommand.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcApiCommand> findAll() {
        return mongoTemplate.findAll(OcApiCommand.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcApiCommand> findAllById(@NonNull Iterable<Long> strings) {
        var res = new LinkedList<OcApiCommand>();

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
        return mongoTemplate.count(new Query(), OcApiCommand.class);
    }

    @Override
    public void deleteById(@NonNull Long s) {
        var query = Criteria.where(OcApiCommand.ID_FIELD)
                .is(s);

        mongoTemplate.remove(new Query(query), OcApiCommand.class);
    }

    @Override
    public void delete(@NonNull OcApiCommand entity) {
        mongoTemplate.remove(entity);
    }

    @Override
    public void deleteAllById(@NonNull Iterable<? extends Long> strings) {
        for (var s : strings)
            deleteById(s);
    }

    @Override
    public void deleteAll(@NonNull Iterable<? extends OcApiCommand> entities) {
        for (var e : entities)
            delete(e);
    }

    @Override
    public void deleteAll() {
        mongoTemplate.remove(new Query(), OcApiCommand.class);
    }

    @Override
    public @NonNull List<OcApiCommand> findByPlayerIdOrderById(long playerId) {
        var query = new Query(Criteria.where(OcApiCommand.PLAYER_ID_FIELD)
                .is(playerId));

        query.with(Sort.by(Sort.Direction.ASC, OcApiCommand.ID_FIELD));
        return mongoTemplate.find(query, OcApiCommand.class);
    }
}
