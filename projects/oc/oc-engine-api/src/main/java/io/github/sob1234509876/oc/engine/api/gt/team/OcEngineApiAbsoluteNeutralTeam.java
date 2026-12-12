package io.github.sob1234509876.oc.engine.api.gt.team;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcEngineApiAbsoluteNeutralTeam implements OcEngineApiTeam {

    @Override
    public boolean isNeutral(@NonNull OcEngineApiTeam team) {
        return !team.equals(this);
    }

    @Override
    public boolean isAlly(@NonNull OcEngineApiTeam team) {
        return team.equals(this);
    }

    @Override
    public boolean isEnemy(@NonNull OcEngineApiTeam team) {
        return false;
    }

    private int color = 0xffffffff;

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private long creationTime = System.currentTimeMillis();

}
