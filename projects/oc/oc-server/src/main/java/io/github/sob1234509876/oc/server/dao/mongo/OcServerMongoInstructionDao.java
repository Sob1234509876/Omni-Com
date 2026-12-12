package io.github.sob1234509876.oc.server.dao.mongo;

import io.github.sob1234509876.oc.server.api.instruction.OcServerApiInstruction;
import io.github.sob1234509876.oc.server.api.instruction.OcServerApiInstructionDao;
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
public class OcServerMongoInstructionDao implements OcServerApiInstructionDao {
    @NonNull
    private MongoTemplate mongoTemplate;

    @Override
    public <S extends OcServerApiInstruction> @NonNull S save(@NonNull S entity) {
        return mongoTemplate.save(entity);
    }

    @Override
    public <S extends OcServerApiInstruction> @NonNull Iterable<S> saveAll(@NonNull Iterable<S> entities) {
        for (var s : entities)
            save(s);

        return entities;
    }

    @Override
    public @NonNull Optional<OcServerApiInstruction> findById(@NonNull String s) {
        return Optional.ofNullable(mongoTemplate.findById(s, OcServerApiInstruction.class));
    }

    @Override
    public boolean existsById(@NonNull String s) {
        var query = Criteria.where(OcServerApiInstruction.NAME_FIELD)
                .is(s);

        return mongoTemplate.exists(new Query(query), OcServerApiInstruction.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcServerApiInstruction> findAll() {
        return mongoTemplate.findAll(OcServerApiInstruction.class);
    }

    @Override
    public @NonNull Iterable<@NonNull OcServerApiInstruction> findAllById(@NonNull Iterable<String> strings) {
        var res = new LinkedList<OcServerApiInstruction>();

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
        return mongoTemplate.count(new Query(), OcServerApiInstruction.class);
    }

    @Override
    public void deleteById(@NonNull String s) {
        var query = Criteria.where(OcServerApiInstruction.NAME_FIELD)
                .is(s);

        mongoTemplate.remove(new Query(query), OcServerApiInstruction.class);
    }

    @Override
    public void delete(@NonNull OcServerApiInstruction entity) {
        mongoTemplate.remove(entity);
    }

    @Override
    public void deleteAllById(@NonNull Iterable<? extends String> strings) {
        for (var s : strings)
            deleteById(s);
    }

    @Override
    public void deleteAll(@NonNull Iterable<? extends OcServerApiInstruction> entities) {
        for (var e : entities)
            delete(e);
    }

    @Override
    public void deleteAll() {
        mongoTemplate.remove(new Query(), OcServerApiInstruction.class);
    }

    @Override
    public @NonNull List<OcServerApiInstruction> findByMode(String mode) {
        var query = Criteria.where(OcServerApiInstruction.MODE_FIELD)
                .is(mode);

        return mongoTemplate.find(new Query(query), OcServerApiInstruction.class);
    }
}
