package io.github.sob1234509876.oc.engine.api.common;

import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiTeam;
import lombok.NonNull;

/**
 * Shared mixin for anything that belongs to a team — shared by
 * {@code OcEngineApiEntity} (the type assigns its instances' default team) and
 * {@code OcEngineApiBuildingInstance} (the live building, whose team can change
 * on capture). The two sit at different levels, but the contract is identical.
 */
public interface OcEngineApiTeamAssignable {

    /** The team this subject belongs to; never {@code null}. */
    @NonNull
    OcEngineApiTeam getTeam();

    /** Moves the subject to the given team. */
    void setTeam(@NonNull OcEngineApiTeam team);

}
