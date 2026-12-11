package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiTeam;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import java.util.Set;

// The player side's own faction team. The engine's absolute ally team is a template only — its
// isAlly answers true for every team, so a unit wearing it never shoots anyone (our side judges
// nobody hostile) while it soaked splash from every camp on the receiving end. This team answers
// from a declared hostile set instead: a team whose name sits in the set below is an enemy, a
// team carrying this same faction name is an ally, everything else is neutral. The hostile set
// is extended by content: a new hostile faction joins by adding its team name here.
@Data
@NoArgsConstructor
public class OcPlayerFactionTeam implements OcEngineApiTeam {

    // The faction's registry key and the ally marker: every team answering this name fights on
    // the player side.
    public static final String FACTION_NAME = "player";

    // The hostile camps by team name; the content set currently fights only the undead.
    private static final Set<String> ENEMY_TEAM_NAMES =
            Set.of(OcTestContentFactory.UNDEAD_TEAM_NAME);

    // The client keys friendly bodies on the ally green the old ally template carried.
    private int color = 0xff00ff00;

    @NonNull
    private String name = FACTION_NAME;

    @NonNull
    private String description =
            "The player faction: hostile to the declared enemy camps, allied with its own.";

    // Fixed zero like every other content entry, so the registered graph stays deterministic.
    private long creationTime = 0L;

    // Name based enemy judgment: an enemy is whatever camp the hostile set names, regardless of
    // the instance identity (a fresh content graph builds a fresh team object per engine).
    @Override
    public boolean isEnemy(@NonNull OcEngineApiTeam team) {
        return ENEMY_TEAM_NAMES.contains(team.getName());
    }

    // Conservative ally judgment: only the same faction name counts, and the enemy check runs
    // first so a hostile camp can never slip in as an ally.
    @Override
    public boolean isAlly(@NonNull OcEngineApiTeam team) {
        return !isEnemy(team) && name.equals(team.getName());
    }

    @Override
    public boolean isNeutral(@NonNull OcEngineApiTeam team) {
        return !isEnemy(team) && !isAlly(team);
    }
}
