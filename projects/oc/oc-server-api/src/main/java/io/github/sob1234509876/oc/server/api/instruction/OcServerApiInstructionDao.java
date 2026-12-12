package io.github.sob1234509876.oc.server.api.instruction;

import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface OcServerApiInstructionDao extends CrudRepository<OcServerApiInstruction, String> {

    List<OcServerApiInstruction> findByMode(String mode);
}
