package io.github.sob1234509876.oc.server.dao.mongo;

import io.github.sob1234509876.oc.server.api.command.OcServerApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommandDao;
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
public class OcServerMongoCommandDao implements OcServerApiCommandDao {
    @NonNull
    private MongoTemplate mongoTemplate;

    @Override
    public <S extends OcServerApiCommand> @NonNull S save(@NonNull S entity) {
        return mongoTemplate.save(entity);
    }

    @Override
    public <S extends OcServerApiCommand> @NonNull Iterable<S> saveAll(@NonNull Iterable<S> entities) {
        for (var s : entities)
            save(s);

        return entities;
    }

    @Override
    public @NonNull Optional<OcServerApiCommand> findById(@NonNull Long s) {
        return Optional.ofNullable(mongoTemplate.findById(s, OcServerApiCommand.class));
    }

    @Override
    public boolean existsById(@NonNull Long s) {
        var query = Criteria.where(OcServerApiCommand.ID_FIELD)
                .is(s);

        return mongoTemplate.exists(new Query(query), OcServerApiCommand.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcServerApiCommand> findAll() {
        return mongoTemplate.findAll(OcServerApiCommand.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcServerApiCommand> findAllById(@NonNull Iterable<Long> strings) {
        var res = new LinkedList<OcServerApiCommand>();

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
        return mongoTemplate.count(new Query(), OcServerApiCommand.class);
    }

    @Override
    public void deleteById(@NonNull Long s) {
        var query = Criteria.where(OcServerApiCommand.ID_FIELD)
                .is(s);

        mongoTemplate.remove(new Query(query), OcServerApiCommand.class);
    }

    @Override
    public void delete(@NonNull OcServerApiCommand entity) {
        mongoTemplate.remove(entity);
    }

    @Override
    public void deleteAllById(@NonNull Iterable<? extends Long> strings) {
        for (var s : strings)
            deleteById(s);
    }

    @Override
    public void deleteAll(@NonNull Iterable<? extends OcServerApiCommand> entities) {
        for (var e : entities)
            delete(e);
    }

    @Override
    public void deleteAll() {
        mongoTemplate.remove(new Query(), OcServerApiCommand.class);
    }

    @Override
    public @NonNull List<OcServerApiCommand> findByPlayerIdOrderById(long playerId) {
        var query = new Query(Criteria.where(OcServerApiCommand.PLAYER_ID_FIELD)
                .is(playerId));

        query.with(Sort.by(Sort.Direction.ASC, OcServerApiCommand.ID_FIELD));
        return mongoTemplate.find(query, OcServerApiCommand.class);
    }
}
