package io.github.sob1234509876.oc.server.api.entity;

import org.springframework.data.repository.CrudRepository;

import java.util.List;

// The persistence edge of the placed portal documents (the ocServerApiPortal collection). The
// boot restore reads every document once — gates are dimension level objects, a handful per
// world — so the whole collection in id order is the one query the server needs.
public interface OcServerApiPortalDocDao extends CrudRepository<OcServerApiPortalDoc, Long> {

    List<OcServerApiPortalDoc> findAllByOrderByIdAsc();

}
