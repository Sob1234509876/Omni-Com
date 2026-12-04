package io.github.sob1234509876.oc.engine.gt.team;

import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiAbsoluteAllyTeam;
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiAbsoluteEnemyTeam;
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiAbsoluteNeutralTeam;
import lombok.experimental.UtilityClass;
import org.jetbrains.annotations.NotNull;

/**
 * The engine's absolute team constants, built on the API's own implementations. One instance per
 * attitude, exposed as a static registry so content can assign a team without registering anything:
 * every entity type and building instance defaults to {@link #NEUTRAL} and content overrides it.
 *
 * <p>Semantics (the "absolute" contract): an ally team is allied with everyone and hostile to
 * nobody; an enemy team is hostile to every team that is not itself; a neutral team is neutral to
 * every team. Colors are the API defaults and fixed, so a client can key on them: ally green
 * ({@code 0xff00ff00}), enemy red ({@code 0xffff0000}), neutral white ({@code 0xffffffff}).
 */
@UtilityClass
public class OcEngineTeams {

    /** Absolute ally: allied with everyone, enemy of nobody. */
    @NotNull
    public static final OcEngineApiAbsoluteAllyTeam ALLY =
            new OcEngineApiAbsoluteAllyTeam("ally", "Absolute ally of every team.");

    /** Absolute enemy: hostile to every team that is not this one. */
    @NotNull
    public static final OcEngineApiAbsoluteEnemyTeam ENEMY =
            new OcEngineApiAbsoluteEnemyTeam("enemy", "Absolute enemy of every non enemy team.");

    /** Absolute neutral: neutral (and never hostile) to every team. */
    @NotNull
    public static final OcEngineApiAbsoluteNeutralTeam NEUTRAL =
            new OcEngineApiAbsoluteNeutralTeam("neutral", "Absolute neutral to every team.");
}
