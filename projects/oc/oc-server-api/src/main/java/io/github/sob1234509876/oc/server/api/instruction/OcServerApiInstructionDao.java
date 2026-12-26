package io.github.sob1234509876.oc.server.api.instruction;

import org.springframework.data.repository.CrudRepository;

// The Spring Data face and the hand-written queries are split on purpose. The daos are not
// Spring Data repositories: each is implemented by hand on MongoTemplate and wired as a plain
// bean. But a `findBy..` declaration on an interface that extends CrudRepository is read as a
// derived query and inspected as one, which is what raised the "Spring Data repository method"
// inspection errors. The queries sit on a sibling interface no Spring Data type is in sight of;
// the two are joined here, so callers, the implementations and the generic CrudRepository use
// keep exactly their types.
public interface OcServerApiInstructionDao extends
        CrudRepository<OcServerApiInstruction, String>,
        OcServerApiInstructionQueries {}
