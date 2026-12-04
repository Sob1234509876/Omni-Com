package io.github.sob1234509876.oc.engine.api.gt.team;

import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiTypeAncestor;
import lombok.NonNull;

public interface OcEngineApiTeam extends OcEngineApiTypeAncestor {

    boolean isNeutral(@NonNull OcEngineApiTeam team);

    boolean isAlly(@NonNull OcEngineApiTeam team);

    boolean isEnemy(@NonNull OcEngineApiTeam team);

    int getColor();

}
