package io.github.sob1234509876.oc.engine.gt.turret;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiTeam;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiBulletInstance;
import io.github.sob1234509876.oc.engine.gt.team.OcEngineTeams;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;
import org.jetbrains.annotations.Nullable;

// Implementation of OcEngineApiBulletInstance: the live half of the bullet pair. The engine keeps
// the remaining flight time and the shooter's id (so a bullet never hits the entity that fired
// it) as extra implementation fields; the bullet flies in its owning chunk's entities list, which
// is what the server push observes. The target records what the shot was aimed at; flight itself
// is rotation only.
@Data
public class OcEngineBulletInstance
        implements OcEngineApiBulletInstance {

    @NonNull
    private final String id;

    @NonNull
    private final OcEngineBullet type;

    private double x;

    private double y;

    private double rotation;

    // Remaining flight ticks; the combat system removes the bullet when it reaches zero.
    @EqualsAndHashCode.Exclude
    private long remainingLifespan;

    // Id of the entity or building that fired this bullet; excluded from value identity.
    @EqualsAndHashCode.Exclude
    @Nullable
    private String shooterId;

    // The shooter camp, stamped by the combat system at fire time from the turret owner's team.
    // Every camp judgment about this shell (splash victims, direct hit candidates) is made from
    // this side — our side judges whether the other is an enemy. The default is the absolute
    // neutral team, which is the no-shooter fallback in itself: a shell that never went through
    // the fire path judges no camp hostile and therefore splashes and lands on nothing.
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @NonNull
    private OcEngineApiTeam team = OcEngineTeams.NEUTRAL;

    // What the shot was aimed at; null when fired without an explicit order.
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Nullable
    private OcEngineApiEntityInstance target;

    // Creates an instance without the type deep copy; prefer the factory in the root package,
    // which fills the remaining lifespan from the type.
    public OcEngineBulletInstance(@NonNull String id, @NonNull OcEngineBullet type) {
        this.id = id;
        this.type = type;
        this.remainingLifespan = type.getLifespan();
    }

    // Arms or clears the aimed-at entity; null clears it.
    @Override
    public void setTarget(@Nullable OcEngineApiEntityInstance target) {
        this.target = target;
    }
}
