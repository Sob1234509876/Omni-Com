package io.github.sob1234509876.oc.engine.api.common.field;

import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiTeam;
import lombok.NonNull;

public interface OcEngineApiHasTeam {

    @NonNull
    OcEngineApiTeam getTeam();

    void setTeam(@NonNull OcEngineApiTeam team);

}
