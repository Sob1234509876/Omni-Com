package io.github.sob1234509876.oc.server.dao.mongo;

import io.github.sob1234509876.oc.server.api.entity.OcServerApiPortalDoc;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiPortalDocDao;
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

// The Mongo edge of the placed portal documents. The collection name is passed explicitly on
// every call: the document class carries only the spring-data-commons annotations (the API
// module's dependency budget), so the collection cannot be named through @Document.
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerMongoPortalDocDao implements OcServerApiPortalDocDao {

    public static final String COLLECTION = "ocServerApiPortal";

    @NonNull
    private MongoTemplate mongoTemplate;

    @Override
    public <S extends OcServerApiPortalDoc> @NonNull S save(@NonNull S entity) {
        return mongoTemplate.save(entity, COLLECTION);
    }

    @Override
    public <S extends OcServerApiPortalDoc> @NonNull Iterable<S> saveAll(@NonNull Iterable<S> entities) {
        for (var s : entities)
            save(s);

        return entities;
    }

    @Override
    public @NonNull Optional<OcServerApiPortalDoc> findById(@NonNull Long s) {
        return Optional.ofNullable(mongoTemplate.findById(s, OcServerApiPortalDoc.class, COLLECTION));
    }

    @Override
    public boolean existsById(@NonNull Long s) {
        var query = Criteria.where(OcServerApiPortalDoc.ID_FIELD)
                .is(s);

        return mongoTemplate.exists(new Query(query), OcServerApiPortalDoc.class, COLLECTION);
    }

    @Override
    public @NonNull Iterable<@NonNull OcServerApiPortalDoc> findAll() {
        return mongoTemplate.find(new Query(), OcServerApiPortalDoc.class, COLLECTION);
    }

    @Override
    public @NonNull Iterable<@NonNull OcServerApiPortalDoc> findAllById(@NonNull Iterable<Long> ids) {
        var res = new LinkedList<OcServerApiPortalDoc>();

        for (var s : ids) {
            var r = findById(s);

            if (r.isEmpty())
                return Collections.emptyList();

            res.add(r.get());
        }

        return Collections.unmodifiableList(res);
    }

    @Override
    public long count() {
        return mongoTemplate.count(new Query(), OcServerApiPortalDoc.class, COLLECTION);
    }

    @Override
    public void deleteById(@NonNull Long s) {
        var query = Criteria.where(OcServerApiPortalDoc.ID_FIELD)
                .is(s);

        mongoTemplate.remove(new Query(query), OcServerApiPortalDoc.class, COLLECTION);
    }

    @Override
    public void delete(@NonNull OcServerApiPortalDoc entity) {
        mongoTemplate.remove(entity, COLLECTION);
    }

    @Override
    public void deleteAllById(@NonNull Iterable<? extends Long> ids) {
        for (var s : ids)
            deleteById(s);
    }

    @Override
    public void deleteAll(@NonNull Iterable<? extends OcServerApiPortalDoc> entities) {
        for (var e : entities)
            delete(e);
    }

    @Override
    public void deleteAll() {
        mongoTemplate.remove(new Query(), OcServerApiPortalDoc.class, COLLECTION);
    }

    @Override
    public @NonNull List<OcServerApiPortalDoc> findAllByOrderByIdAsc() {
        var query = new Query();
        query.with(Sort.by(Sort.Direction.ASC, OcServerApiPortalDoc.ID_FIELD));
        return mongoTemplate.find(query, OcServerApiPortalDoc.class, COLLECTION);
    }
}
