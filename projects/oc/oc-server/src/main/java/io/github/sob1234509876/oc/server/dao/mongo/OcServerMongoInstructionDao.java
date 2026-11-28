package io.github.sob1234509876.oc.server.dao.mongo;

import io.github.sob1234509876.oc.server.api.instruction.OcApiInstruction;
import io.github.sob1234509876.oc.server.api.instruction.OcApiInstructionDao;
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
public class OcServerMongoInstructionDao implements OcApiInstructionDao {
    @NonNull
    private MongoTemplate mongoTemplate;

    @Override
    public <S extends OcApiInstruction> @NonNull S save(@NonNull S entity) {
        return mongoTemplate.save(entity);
    }

    @Override
    public <S extends OcApiInstruction> @NonNull Iterable<S> saveAll(@NonNull Iterable<S> entities) {
        for (var s : entities)
            save(s);

        return entities;
    }

    @Override
    public @NonNull Optional<OcApiInstruction> findById(@NonNull String s) {
        return Optional.ofNullable(mongoTemplate.findById(s, OcApiInstruction.class));
    }

    @Override
    public boolean existsById(@NonNull String s) {
        var query = Criteria.where(OcApiInstruction.NAME_FIELD)
                .is(s);

        return mongoTemplate.exists(new Query(query), OcApiInstruction.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcApiInstruction> findAll() {
        return mongoTemplate.findAll(OcApiInstruction.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcApiInstruction> findAllById(@NonNull Iterable<String> strings) {
        var res = new LinkedList<OcApiInstruction>();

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
        return mongoTemplate.count(new Query(), OcApiInstruction.class);
    }

    @Override
    public void deleteById(@NonNull String s) {
        var query = Criteria.where(OcApiInstruction.NAME_FIELD)
                .is(s);

        mongoTemplate.remove(new Query(query), OcApiInstruction.class);
    }

    @Override
    public void delete(@NonNull OcApiInstruction entity) {
        mongoTemplate.remove(entity);
    }

    @Override
    public void deleteAllById(@NonNull Iterable<? extends String> strings) {
        for (var s : strings)
            deleteById(s);
    }

    @Override
    public void deleteAll(@NonNull Iterable<? extends OcApiInstruction> entities) {
        for (var e : entities)
            delete(e);
    }

    @Override
    public void deleteAll() {
        mongoTemplate.remove(new Query(), OcApiInstruction.class);
    }

    @Override
    public @NonNull List<OcApiInstruction> findByMode(String mode) {
        var query = Criteria.where(OcApiInstruction.MODE_FIELD)
                .is(mode);

        return mongoTemplate.find(new Query(query), OcApiInstruction.class);
    }
}
