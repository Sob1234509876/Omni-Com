package io.github.sob1234509876.oc.engine.gt.turret;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiTeam;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiBulletInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.team.OcEngineTeams;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;
import org.jetbrains.annotations.Nullable;

// Implementation of OcEngineApiBulletInstance: the live half of the bullet pair. The engine keeps
// the remaining flight time and the shooter's id (so a bullet never hits the entity that fired
// it) as extra implementation fields; the bullet flies in its owning chunk's entities list, which
// is what the server push observes. The target is what the shot was aimed at and what the combat
// system steers the shell toward every tick; when the target is gone (dead, removed, carried away
// or in another dimension) the shell is removed too. A shell that was never armed with a target
// flies straight along its last heading instead.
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

    // The contact this shell made at the end of its last flight step, settled at the start of
    // the next tick's bullet phase. The shell has already stopped and reported the contact
    // position in that step's bullets frame; while pending it does not move, home, expire or get
    // intercepted. Exactly one of the two is set while a contact is pending, neither while the
    // shell is still flying.
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Nullable
    private OcEngineEntityInstance contactEntity;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Nullable
    private OcEngineBuildingInstance contactBuilding;

    // The step end of the contact tick: the old single-tick hit resolved its splash at the
    // shell's step end, so the pending settlement keeps that point and the splash geometry stays
    // unchanged; only the reported (contact frame) position is pulled back to the touch point.
    // Only meaningful while a contact is pending.
    @EqualsAndHashCode.Exclude
    private double contactImpactX;

    @EqualsAndHashCode.Exclude
    private double contactImpactY;

    // Whether the shell has already touched a body or building and waits for the next tick's
    // settlement; the victim is read with getContactEntity()/getContactBuilding().
    public boolean isContactPending() {
        return contactEntity != null || contactBuilding != null;
    }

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

    // What the shot was aimed at; the combat system homes the shell on this target every tick
    // while it is live, and removes the shell as soon as the target is gone. Null when the shot
    // was never armed with a hostile target (a same-camp explicit target or a manually staged
    // shell): those fly straight.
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
