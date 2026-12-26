package io.github.sob1234509876.oc.server.api.instruction;

import java.util.List;

// The hand-written queries of OcServerApiInstructionDao; see that interface for why they sit apart.
public interface OcServerApiInstructionQueries {

    List<OcServerApiInstruction> findByMode(String mode);
}
