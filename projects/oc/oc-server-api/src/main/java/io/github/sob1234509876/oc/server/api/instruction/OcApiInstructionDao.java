package io.github.sob1234509876.oc.server.api.instruction;

import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface OcApiInstructionDao extends CrudRepository<OcApiInstruction, String> {

    List<OcApiInstruction> findByMode(String mode);
}
