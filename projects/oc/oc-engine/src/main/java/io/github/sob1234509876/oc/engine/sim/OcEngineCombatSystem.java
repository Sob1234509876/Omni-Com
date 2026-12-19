package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEnginePreciseLocation;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityInstance;
import io.github.sob1234509876.oc.engine.api.gt.team.OcEngineApiTeam;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBulletInstance;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurretInstance;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiAttackOrder;
import io.github.sob1234509876.oc.engine.api.order.OcEngineApiOrder;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBulletInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import io.github.sob1234509876.oc.engine.order.OcEngineOrderQueue;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

// Fourth in the pipeline, right after movement: runs one combat step. A turret no longer deals
// instant damage but spawns a bullet instance that flies with its own lifespan, and an anti
// bullet battery intercepts bullets within its range by spending power. A shell configured with
// a splash radius deals its direct hit first and then splashes the area around the impact onto
// the shooter's enemies, falling off with the squared relative distance.
//
// Camp direction ("our side judges whether the other is an enemy"): the shooter's team is
// stamped onto the bullet at fire time, and every camp judgment about that shell is made from
// the shooter's side — direct hit candidates and splash victims alike must be teams the shooter
// judges hostile, and the turret's automatic acquisition is filtered the same way. A shell on
// the default neutral team judges no camp hostile, so it neither lands nor splashes.
//
// Facing ownership: the combat system never writes an entity body rotation — entity heading is
// the movement system's business (it writes the direction of the actual step). Only turret
// instances rotate on combat business, tracking their resolved target, and bullets fly along
// the firing direction.
//
// The step is ordered: attack orders march first (the chaser steps towards its target before the
// shots of this tick fly), then the bullets fly (so a hit lands on the position the target
// actually occupies), then the batteries intercept, then the turrets cool down and fire. Turrets
// always free fire on automatic acquisition — an OcEngineApiAttackOrder never arms a turret
// explicitly; enemies met on the way take shots but do not change the chase, and the order
// completes when its target dies. The same acquisition query powers the attack move cooperation:
// the movement system asks engagementTarget whether an enemy stands inside weapon range and
// pauses the path advance for that tick. Nothing draws a random number or reads a clock: the
// nearest candidate wins by squared distance with the id as the tie breaker, so the same world
// state always produces the same shot.
public final class OcEngineCombatSystem implements OcEngineSimulationSystem {

    // A chaser this close to its target stops marching and holds position.
    private static final double CHASE_CLOSE_RADIUS = 0.75d;

    // The building footprint sweep stride of the hit path, in tiles.
    private static final double BUILDING_SWEEP_STRIDE = 0.5d;

    @Override
    public @NonNull String name() {
        return "combat";
    }

    @Override
    public void tick(@NonNull OcEngine engine) {
        for (OcEngineDimension dimension : engine.dimensions()) {
            List<OcEngineChunk> chunks = chunksOf(dimension);
            for (OcEngineChunk chunk : chunks) {
                stepAttackOrders(engine, dimension, chunk);
            }
            for (OcEngineChunk chunk : chunks) {
                stepBullets(dimension, chunk);
            }
            for (OcEngineChunk chunk : chunks) {
                interceptBullets(chunk);
            }
            for (OcEngineChunk chunk : chunks) {
                stepTurrets(engine, chunk);
            }
        }
    }

    // Attack order march: every entity whose queue executes an attack order resolves its target
    // kind. An entity target runs the classic chase (the movement step primitive, so terrain
    // still slides the step), a building target runs the footprint assault; one work unit is
    // added per marching tick. The order completes — not progress driven — when the target dies
    // or left the world.
    private void stepAttackOrders(@NonNull OcEngine engine, @NonNull OcEngineDimension dimension,
            @NonNull OcEngineChunk chunk) {
        for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
            OcEngineApiAttackOrder order = entity.getOrderQueue().getCurrent().get().orElse(null)
                    instanceof OcEngineApiAttackOrder attack ? attack : null;
            if (order == null) {
                continue;
            }
            OcEngineOrderQueue<OcEngineApiOrder> queue =
                    OcEngineOrderQueue.engine(entity.getOrderQueue());
            OcEngineApiInstanceAncestor<?> target = order.getTarget();
            if (target instanceof OcEngineEntityInstance concreteTarget) {
                chaseEntity(engine, dimension, entity, concreteTarget, queue);
            } else if (target instanceof OcEngineBuildingInstance concreteBuilding) {
                assaultBuilding(engine, dimension, entity, concreteBuilding, queue);
            } else {
                // A foreign target kind cannot be chased: the order completes unused.
                queue.clearCurrent();
            }
        }
    }

    // The entity chase: step towards the live position, hold inside striking distance.
    private void chaseEntity(@NonNull OcEngine engine, @NonNull OcEngineDimension dimension,
            @NonNull OcEngineEntityInstance entity,
            @NonNull OcEngineEntityInstance target,
            @NonNull OcEngineOrderQueue<OcEngineApiOrder> queue) {
        if (target.getChunk() == null
                || OcEngineAmounts.natural(target.getHealth()).isZero()) {
            // The chase is over: target dead or gone, the order completes.
            queue.clearCurrent();
            return;
        }
        if (target.getLocation().getDimension() != dimension) {
            // Chasing across dimensions is not a thing; only portals move entities.
            return;
        }
        double fromX = entity.getLocation().getX();
        double fromY = entity.getLocation().getY();
        double dx = target.getLocation().getX() - fromX;
        double dy = target.getLocation().getY() - fromY;
        double distance = Math.sqrt(dx * dx + dy * dy);
        // The entity body never turns towards the target here: facing belongs to the movement
        // system alone (it writes the heading of the actual step). The turret aiming below is
        // the only combat-side rotation.
        if (distance <= CHASE_CLOSE_RADIUS) {
            // In striking distance: hold position, the turrets do the rest.
            return;
        }
        double stepLength = entity.getType().getMaxSpeed();
        if (stepLength <= 0d) {
            return;
        }
        double[] resolved = OcEngineMovementSystem.resolveStep(engine.passability(dimension),
                fromX, fromY, dx / distance * stepLength, dy / distance * stepLength);
        double travelled = Math.sqrt(Math.pow(resolved[0] - fromX, 2d)
                + Math.pow(resolved[1] - fromY, 2d));
        if (travelled <= 1e-4d) {
            return;
        }
        entity.setLocation(new OcEnginePreciseLocation(dimension, resolved[0], resolved[1]));
        queue.addProgress(OcEngineAmounts.ONE);
    }

    // The building assault: the chase marches on the footprint centre, and in contact — the
    // footprint rectangle expanded by the chase close radius, the simplest footprint test — the
    // attacker batters the building directly through the same damage arithmetic the bullets use
    // (shield first, then health), one blow per tick carrying the total weapon damage of the
    // attacker's turrets. A building at zero health is lifted off its anchor tile by the damage
    // path (chunk removeBuilding) and the order completes; an unarmed attacker keeps the siege
    // going until the timeout budget drops the order.
    private void assaultBuilding(@NonNull OcEngine engine, @NonNull OcEngineDimension dimension,
            @NonNull OcEngineEntityInstance entity,
            @NonNull OcEngineBuildingInstance building,
            @NonNull OcEngineOrderQueue<OcEngineApiOrder> queue) {
        if (building.getChunk() == null
                || OcEngineAmounts.natural(building.getHealth()).isZero()) {
            // The assault is over: the building died or was unplaced, the order completes.
            queue.clearCurrent();
            return;
        }
        if (building.getLocation().getDimension() != dimension) {
            // Assaulting across dimensions is not a thing; only portals move instances.
            return;
        }
        double centerX = building.getLocation().getX() + building.getType().getWidth() / 2d;
        double centerY = building.getLocation().getY() + building.getType().getHeight() / 2d;
        double fromX = entity.getLocation().getX();
        double fromY = entity.getLocation().getY();
        double dx = centerX - fromX;
        double dy = centerY - fromY;
        // Same facing rule as the entity chase: the body keeps its movement heading, only the
        // turrets rotate (they aim in their own step below).
        boolean inContact = Math.abs(fromX - centerX)
                <= building.getType().getWidth() / 2d + CHASE_CLOSE_RADIUS
                && Math.abs(fromY - centerY)
                <= building.getType().getHeight() / 2d + CHASE_CLOSE_RADIUS;
        if (!inContact) {
            double distance = Math.sqrt(dx * dx + dy * dy);
            double stepLength = entity.getType().getMaxSpeed();
            if (stepLength <= 0d || distance <= 1e-12d) {
                return;
            }
            double[] resolved = OcEngineMovementSystem.resolveStep(engine.passability(dimension),
                    fromX, fromY, dx / distance * stepLength, dy / distance * stepLength);
            double travelled = Math.sqrt(Math.pow(resolved[0] - fromX, 2d)
                    + Math.pow(resolved[1] - fromY, 2d));
            if (travelled <= 1e-4d) {
                return;
            }
            entity.setLocation(new OcEnginePreciseLocation(dimension, resolved[0], resolved[1]));
            queue.addProgress(OcEngineAmounts.ONE);
            return;
        }
        queue.addProgress(OcEngineAmounts.ONE);
        OcGggIntegerNumber damage = OcEngineAmounts.ZERO;
        for (OcEngineApiTurretInstance turret : entity.getTurrets()) {
            damage = OcEngineAmounts.add(damage, turret.getType().getBullet().getDamage());
        }
        if (damage.isZero()) {
            return;
        }
        applyDamage(building, damage);
        if (OcEngineAmounts.natural(building.getHealth()).isZero()) {
            queue.clearCurrent();
        }
    }

    // The attack move cooperation query: the nearest enemy of the walker's own camp within the
    // weapon range of any of the entity's turrets, or null when nothing threatens. The movement
    // system pauses an attack move walk while this answers non-null.
    public OcEngineEntityInstance engagementTarget(@NonNull OcEngineEntityInstance entity,
            @NonNull OcEngineChunk chunk) {
        double range = 0d;
        for (OcEngineApiTurretInstance turret : entity.getTurrets()) {
            range = Math.max(range, turret.getType().getBullet().getLifespan()
                    * turret.getType().getBullet().getSpeed());
        }
        if (range <= 0d) {
            return null;
        }
        return nearestInRange(chunk, entity.getLocation().getX(), entity.getLocation().getY(),
                range, entity.getId(), entity.getType().getTeam());
    }

    // Steps every bullet: flight time, movement, chunk re-bucket, hit detection and damage.
    private void stepBullets(@NonNull OcEngineDimension dimension, @NonNull OcEngineChunk chunk) {
        for (OcEngineBulletInstance bullet : OcEngineChunkAccess.bulletsIn(chunk)) {
            bullet.setRemainingLifespan(bullet.getRemainingLifespan() - 1);
            if (bullet.getRemainingLifespan() <= 0) {
                OcEngineChunkAccess.removeBullet(chunk, bullet);
                continue;
            }
            double radians = bullet.getRotation() * 2d * Math.PI;
            bullet.setX(bullet.getX() + Math.cos(radians) * bullet.getType().getSpeed());
            bullet.setY(bullet.getY() + Math.sin(radians) * bullet.getType().getSpeed());
            rebucketBullet(dimension, chunk, bullet);
            hit(chunk, bullet);
        }
    }

    // Moves the bullet into the chunk its new position belongs to.
    private void rebucketBullet(@NonNull OcEngineDimension dimension, @NonNull OcEngineChunk current,
            @NonNull OcEngineBulletInstance bullet) {
        long chunkX = OcEngineChunkAccess.chunkOf(bullet.getX());
        long chunkY = OcEngineChunkAccess.chunkOf(bullet.getY());
        if (current.getX() == chunkX && current.getY() == chunkY) {
            return;
        }
        OcEngineChunkAccess.removeBullet(current, bullet);
        OcEngineChunkAccess.addBullet(dimension.loadChunk(chunkX, chunkY), bullet);
    }

    // Damage application: the shield absorbs first, the remainder hits health with saturating
    // subtraction, and a target at zero health is removed from its chunk. Entities and buildings
    // are both legitimate targets. After a consumed hit the shell's splash share resolves around
    // the impact point.
    private void hit(@NonNull OcEngineChunk chunk, @NonNull OcEngineBulletInstance bullet) {
        OcGggIntegerNumber damage = OcEngineAmounts.natural(bullet.getType().getDamage());
        OcEngineEntityInstance entityTarget = nearestEntityTarget(chunk, bullet);
        if (entityTarget != null) {
            applyDamage(entityTarget, damage);
            applySplash(chunk, bullet, entityTarget);
            OcEngineChunkAccess.removeBullet(chunk, bullet);
            return;
        }
        OcEngineBuildingInstance buildingTarget = buildingUnder(chunk, bullet,
                bullet.getShooterId());
        if (buildingTarget != null) {
            applyDamage(buildingTarget, damage);
            applySplash(chunk, bullet, null);
            OcEngineChunkAccess.removeBullet(chunk, bullet);
        }
    }

    // The splash share of a shell, resolved once per consumed hit: around the impact point
    // (the bullet's x/y), entities the SHOOTER judges hostile (bullet.getTeam().isEnemy of the
    // victim's team) within the splash radius take floor(splash * (1 - (d/r)^2)) damage — the
    // squared relative distance is the physical falloff of a radial burst (full damage at the
    // centre, zero at the rim), clamped at zero. The shooter's own camp and every team the
    // shooter does not judge hostile are spared, so an absolute ally shooter — allied with
    // everyone — splashes nobody by construction. The directly struck entity is skipped — it
    // already took the direct hit and must not take the splash on top, and the shooter id is
    // excluded outright like the direct hit. Splash victims are entities only, never buildings;
    // the sweep is chunk scoped like every other combat query. A bullet without a shooter camp
    // (it never went through the fire path — theoretically impossible) splashes nothing.
    private void applySplash(@NonNull OcEngineChunk chunk, @NonNull OcEngineBulletInstance bullet,
            @Nullable OcEngineEntityInstance struck) {
        double radius = bullet.getType().getSplashRadius();
        if (radius <= 0d || bullet.getType().getSplashDamage().isZero()) {
            return;
        }
        OcEngineApiTeam shooterTeam = bullet.getTeam();
        if (shooterTeam == null) {
            // No shooter camp recorded: no camp to judge from, so no splash.
            return;
        }
        double splash = bullet.getType().getSplashDamage().asBigIntegerNumber()
                .map(OcGggBigIntegerNumber::getBigInteger)
                .orElse(BigInteger.ZERO)
                .doubleValue();
        if (splash <= 0d) {
            return;
        }
        for (OcEngineEntityInstance victim : OcEngineChunkAccess.entitiesIn(chunk)) {
            if (victim == struck || victim.getId().equals(bullet.getShooterId())) {
                continue;
            }
            if (!shooterTeam.isEnemy(victim.getType().getTeam())) {
                continue;
            }
            double dx = victim.getLocation().getX() - bullet.getX();
            double dy = victim.getLocation().getY() - bullet.getY();
            double distance = Math.sqrt(dx * dx + dy * dy);
            if (distance > radius) {
                continue;
            }
            long amount = (long) Math.floor(splash * Math.max(0d,
                    1d - (distance / radius) * (distance / radius)));
            if (amount <= 0L) {
                continue;
            }
            applyDamage(victim, OcEngineAmounts.natural(amount));
        }
    }

    // The nearest entity the bullet's flight segment this tick overlaps, excluding the shooter
    // and every entity the shooter does not judge hostile — a shell flies through its own camp,
    // it never lands on it. The check sweeps the whole segment the shell flew (the previous
    // position up to the current one), not just its endpoint: the hit samples once per tick, so
    // an endpoint-only test would let a fast shell step over the very bodies a chaser holds
    // contact with — the shell physically crossed them between samples. The body centre is
    // projected onto the segment (clamped to it) and a projection within the body radius counts
    // as crossed; the nearest crossing wins by squared distance with the id as the tie breaker.
    private OcEngineEntityInstance nearestEntityTarget(@NonNull OcEngineChunk chunk,
            @NonNull OcEngineBulletInstance bullet) {
        OcEngineApiTeam shooterTeam = bullet.getTeam();
        double toX = bullet.getX();
        double toY = bullet.getY();
        double radians = bullet.getRotation() * 2d * Math.PI;
        double speed = bullet.getType().getSpeed();
        double stepX = Math.cos(radians) * speed;
        double stepY = Math.sin(radians) * speed;
        double fromX = toX - stepX;
        double fromY = toY - stepY;
        double lengthSquared = stepX * stepX + stepY * stepY;
        OcEngineEntityInstance best = null;
        double bestDistance = Double.MAX_VALUE;
        for (OcEngineEntityInstance candidate : OcEngineChunkAccess.entitiesIn(chunk)) {
            if (candidate.getId().equals(bullet.getShooterId())) {
                continue;
            }
            if (shooterTeam == null
                    || !shooterTeam.isEnemy(candidate.getType().getTeam())) {
                continue;
            }
            double t = lengthSquared <= 1e-12d ? 0d
                    : ((candidate.getLocation().getX() - fromX) * stepX
                            + (candidate.getLocation().getY() - fromY) * stepY) / lengthSquared;
            t = Math.max(0d, Math.min(1d, t));
            double dx = fromX + t * stepX - candidate.getLocation().getX();
            double dy = fromY + t * stepY - candidate.getLocation().getY();
            double distance = dx * dx + dy * dy;
            double reach = candidate.getType().getRadius();
            if (distance > reach * reach) {
                continue;
            }
            if (distance < bestDistance
                    || (distance == bestDistance && best != null
                            && candidate.getId().compareTo(best.getId()) < 0)) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }

    // Whether the bullet's flight segment crosses the building footprint rectangle, sampled at
    // fixed half tile strides along the segment (the endpoint sample alone would let a fast
    // shell hop clean over a one by one wall between ticks).
    private OcEngineBuildingInstance buildingUnder(@NonNull OcEngineChunk chunk,
            @NonNull OcEngineBulletInstance bullet, String shooterId) {
        double toX = bullet.getX();
        double toY = bullet.getY();
        double radians = bullet.getRotation() * 2d * Math.PI;
        double speed = bullet.getType().getSpeed();
        double stepX = Math.cos(radians) * speed;
        double stepY = Math.sin(radians) * speed;
        int samples = (int) Math.ceil(speed / BUILDING_SWEEP_STRIDE) + 1;
        for (OcEngineBuildingInstance building : OcEngineChunkAccess.buildingsIn(chunk)) {
            if (building.getId().equals(shooterId)) {
                continue;
            }
            for (int i = 0; i < samples; i++) {
                double t = samples == 1 ? 0d : (double) i / (samples - 1);
                double x = toX - stepX + t * stepX;
                double y = toY - stepY + t * stepY;
                if (insideFootprint(building, x, y)) {
                    return building;
                }
            }
        }
        return null;
    }

    // Whether the point lies inside the building footprint rectangle.
    private static boolean insideFootprint(@NonNull OcEngineBuildingInstance building,
            double x, double y) {
        double centerX = building.getLocation().getX() + building.getType().getWidth() / 2d;
        double centerY = building.getLocation().getY() + building.getType().getHeight() / 2d;
        return Math.abs(x - centerX) <= building.getType().getWidth() / 2d
                && Math.abs(y - centerY) <= building.getType().getHeight() / 2d;
    }

    private void applyDamage(@NonNull OcEngineEntityInstance victim,
            @NonNull OcGggIntegerNumber damage) {
        OcGggIntegerNumber shield = OcEngineAmounts.natural(victim.getShield());
        OcGggIntegerNumber absorbed = OcEngineAmounts.min(shield, damage);
        OcGggIntegerNumber remainder = OcEngineAmounts.subtractClamped(damage, absorbed);
        victim.setShield(OcEngineAmounts.subtractClamped(shield, absorbed));
        OcGggIntegerNumber health = OcEngineAmounts.subtractClamped(victim.getHealth(), remainder);
        victim.setHealth(health);
        if (health.isZero()) {
            removeFromWorld(victim);
        }
    }

    private void applyDamage(@NonNull OcEngineBuildingInstance victim,
            @NonNull OcGggIntegerNumber damage) {
        OcGggIntegerNumber shield = OcEngineAmounts.natural(victim.getShield());
        OcGggIntegerNumber absorbed = OcEngineAmounts.min(shield, damage);
        OcGggIntegerNumber remainder = OcEngineAmounts.subtractClamped(damage, absorbed);
        victim.setShield(OcEngineAmounts.subtractClamped(shield, absorbed));
        OcGggIntegerNumber health = OcEngineAmounts.subtractClamped(victim.getHealth(), remainder);
        victim.setHealth(health);
        if (health.isZero()) {
            OcEngineChunk chunk = victim.getChunk();
            if (chunk != null) {
                chunk.removeBuilding(victim);
            }
        }
    }

    private void removeFromWorld(@NonNull OcEngineEntityInstance victim) {
        OcEngineChunk chunk = victim.getChunk();
        if (chunk != null) {
            chunk.getEntities().remove(victim);
            victim.setChunk(null);
        }
    }

    // Anti bullet batteries: the nearest bullet within range is destroyed when the battery's
    // power covers the bullet's power requirement, which is then subtracted; the regeneration
    // phase recharges the battery.
    private void interceptBullets(@NonNull OcEngineChunk chunk) {
        List<OcEngineEntityInstance> entities = OcEngineChunkAccess.entitiesIn(chunk);
        for (OcEngineEntityInstance entity : entities) {
            for (OcEngineAntiBulletInstance battery : entity.getAntiBullet()) {
                intercept(chunk, entity.getLocation().getX(), entity.getLocation().getY(), battery);
            }
        }
        for (OcEngineBuildingInstance building : OcEngineChunkAccess.buildingsIn(chunk)) {
            for (OcEngineAntiBulletInstance battery : building.getAntiBullet()) {
                intercept(chunk, building.getLocation().getX() + 0.5d,
                        building.getLocation().getY() + 0.5d, battery);
            }
        }
    }

    private void intercept(@NonNull OcEngineChunk chunk, double centerX, double centerY,
            @NonNull OcEngineAntiBulletInstance battery) {
        double range = battery.getType().getRange();
        OcEngineBulletInstance target = null;
        double bestDistance = Double.MAX_VALUE;
        for (OcEngineBulletInstance bullet : OcEngineChunkAccess.bulletsIn(chunk)) {
            double dx = bullet.getX() - centerX;
            double dy = bullet.getY() - centerY;
            double distance = dx * dx + dy * dy;
            if (distance > range * range) {
                continue;
            }
            if (distance < bestDistance
                    || (distance == bestDistance && target != null
                            && bullet.getId().compareTo(target.getId()) < 0)) {
                target = bullet;
                bestDistance = distance;
            }
        }
        if (target == null) {
            return;
        }
        OcGggIntegerNumber needed = OcEngineAmounts.natural(target.getType().getPowerNeededToDestroy());
        if (OcEngineAmounts.atLeast(battery.getCurrentPower(), needed)) {
            OcEngineChunkAccess.removeBullet(chunk, target);
            battery.setCurrentPower(OcEngineAmounts.subtractClamped(battery.getCurrentPower(), needed));
        }
    }

    // Turrets: cool down, resolve the target (the explicit instance target first, then the
    // nearest entity the owner's camp judges hostile in the derived range lifespan * speed) and
    // fire a bullet instance into the owner's chunk. The owner camp is the entity type's team
    // for entities and the building instance's team for buildings.
    private void stepTurrets(@NonNull OcEngine engine, @NonNull OcEngineChunk chunk) {
        List<OcEngineEntityInstance> entities = OcEngineChunkAccess.entitiesIn(chunk);
        for (OcEngineEntityInstance entity : entities) {
            for (OcEngineApiTurretInstance turret : entity.getTurrets()) {
                stepTurret(engine, turret, entity.getLocation().getX(),
                        entity.getLocation().getY(), entity.getId(),
                        entity.getType().getTeam(), chunk);
            }
        }
        for (OcEngineBuildingInstance building : OcEngineChunkAccess.buildingsIn(chunk)) {
            for (OcEngineApiTurretInstance turret : building.getTurrets()) {
                stepTurret(engine, turret, building.getLocation().getX()
                                + building.getType().getWidth() / 2d,
                        building.getLocation().getY() + building.getType().getHeight() / 2d,
                        building.getId(), building.getTeam(), chunk);
            }
        }
    }

    private void stepTurret(@NonNull OcEngine engine, @NonNull OcEngineApiTurretInstance turret,
            double centerX, double centerY, @NonNull String ownerId,
            @NonNull OcEngineApiTeam shooterTeam, @NonNull OcEngineChunk chunk) {
        turret.setTicksSinceAttack(turret.getTicksSinceAttack() + 1);
        OcEngineEntityInstance target = resolveTarget(turret, centerX, centerY, ownerId,
                shooterTeam, chunk);
        if (target == null) {
            return;
        }
        double dx = target.getLocation().getX() - centerX;
        double dy = target.getLocation().getY() - centerY;
        // Turret instances are the only thing combat turns: the barrel tracks the target even
        // while the carrier body keeps its movement heading. The turret type's rotation speed
        // integrates the turn, so a slow barrel swings onto the target over several ticks.
        if (dx * dx + dy * dy > 1e-12d) {
            turret.setRotation(OcEngineMovementSystem.rotateToward(turret.getRotation(),
                    OcEngineMovementSystem.rotationOf(dx, dy),
                    turret.getType().getRotationSpeed()));
        }
        if (turret.getTicksSinceAttack() < Math.max(1, turret.getType().getTicksPerAttack())) {
            return;
        }
        fire(engine, chunk, turret, centerX, centerY, ownerId, shooterTeam, dx, dy);
    }

    // Target resolution: the explicit target armed on the turret instance when it is a live
    // entity, otherwise the nearest hostile entity within the derived range, excluding the
    // turret's own carrier. Explicit targets that died are cleared so they do not linger.
    private OcEngineEntityInstance resolveTarget(@NonNull OcEngineApiTurretInstance turret,
            double centerX, double centerY, @NonNull String ownerId,
            @NonNull OcEngineApiTeam shooterTeam, @NonNull OcEngineChunk chunk) {
        OcEngineApiEntityInstance explicit = turret.getTarget();
        if (explicit instanceof OcEngineEntityInstance entity) {
            if (entity.getChunk() != null
                    && OcEngineAmounts.natural(entity.getHealth()).isPositive()) {
                return entity;
            }
            turret.setTarget(null);
        }
        return nearestAcquisition(turret, centerX, centerY, ownerId, shooterTeam, chunk);
    }

    // The nearest hostile entity within the derived range by squared distance, id as tie breaker.
    private OcEngineEntityInstance nearestAcquisition(@NonNull OcEngineApiTurretInstance turret,
            double centerX, double centerY, @NonNull String ownerId,
            @NonNull OcEngineApiTeam shooterTeam, @NonNull OcEngineChunk chunk) {
        double range = turret.getType().getBullet().getLifespan()
                * turret.getType().getBullet().getSpeed();
        return nearestInRange(chunk, centerX, centerY, range, ownerId, shooterTeam);
    }

    // The nearest entity of the chunk within range of the centre that the shooter camp judges
    // hostile, excluding the owner, by squared distance with the id as the tie breaker — the one
    // deterministic acquisition rule turret firing and attack move engagement both share. Two
    // units of one camp never shoot at each other: same-camp and neutral candidates are skipped.
    private static OcEngineEntityInstance nearestInRange(@NonNull OcEngineChunk chunk,
            double centerX, double centerY, double range, @NonNull String ownerId,
            @Nullable OcEngineApiTeam shooterTeam) {
        OcEngineEntityInstance best = null;
        double bestDistance = Double.MAX_VALUE;
        for (OcEngineEntityInstance candidate : OcEngineChunkAccess.entitiesIn(chunk)) {
            if (candidate.getId().equals(ownerId)) {
                continue;
            }
            if (shooterTeam == null
                    || !shooterTeam.isEnemy(candidate.getType().getTeam())) {
                continue;
            }
            double dx = candidate.getLocation().getX() - centerX;
            double dy = candidate.getLocation().getY() - centerY;
            double distance = dx * dx + dy * dy;
            if (distance > range * range) {
                continue;
            }
            if (distance < bestDistance
                    || (distance == bestDistance && best != null
                            && candidate.getId().compareTo(best.getId()) < 0)) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }

    // Spawns the bullet and resets the cooldown; the bullet flies in the turret's chunk. The
    // shooter camp rides the bullet, so the splash and the direct hit judge from the shooter's
    // side no matter where the shell lands.
    private void fire(@NonNull OcEngine engine, @NonNull OcEngineChunk chunk,
            @NonNull OcEngineApiTurretInstance turret, double centerX, double centerY,
            @NonNull String ownerId, @NonNull OcEngineApiTeam shooterTeam, double dx, double dy) {
        OcEngineBulletInstance bullet = new OcEngineBulletInstance(engine.nextInstanceId(),
                (OcEngineBullet) turret.getType().getBullet());
        bullet.setX(centerX);
        bullet.setY(centerY);
        bullet.setRotation(OcEngineMovementSystem.rotationOf(dx, dy));
        bullet.setShooterId(ownerId);
        bullet.setTeam(shooterTeam);
        if (turret.getTarget() != null) {
            bullet.setTarget(turret.getTarget());
        }
        OcEngineChunkAccess.addBullet(chunk, bullet);
        turret.setTicksSinceAttack(0);
    }

    @NonNull
    private List<OcEngineChunk> chunksOf(@NonNull OcEngineDimension dimension) {
        List<OcEngineChunk> chunks = new ArrayList<>();
        for (io.github.sob1234509876.oc.engine.api.OcEngineApiChunk raw : dimension.getLoadedChunks()) {
            if (raw instanceof OcEngineChunk chunk) {
                chunks.add(chunk);
            }
        }
        return chunks;
    }
}
