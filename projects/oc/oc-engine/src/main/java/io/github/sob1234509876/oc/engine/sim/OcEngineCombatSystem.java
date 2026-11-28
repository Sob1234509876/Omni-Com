package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuildingInstance;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineAntiBulletInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBulletInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurretInstance;
import io.github.sob1234509876.oc.engine.task.OcEngineAttackTask;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineApiTurretInstance;
import io.github.sob1234509876.oc.googology.Natural;
import lombok.NonNull;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Phase 400: runs one combat step. Ported from the old {@code oc-rts-engine} {@code CombatSystem},
 * retargeted to the new turret/bullet/anti-bullet model: a turret no longer deals instant damage but
 * spawns a bullet instance that flies with its own lifespan, and an anti bullet battery intercepts
 * bullets within its range by spending power.
 *
 * <p>The step is ordered: bullets fly first (so a hit lands on the position the target actually
 * occupies), then the batteries intercept, then the turrets cool down and fire. Nothing draws a
 * random number or reads a clock: the nearest candidate wins by squared distance with the id as the
 * tie breaker, so the same world state always produces the same shot.
 */
public final class OcEngineCombatSystem implements OcEngineSimulationSystem {

    /** Explicit targets per turret id, set by attack tasks; cleared when the target dies. */
    @NonNull
    private final Map<String, OcEngineApiInstanceAncestor<?>> explicitTargets = new LinkedHashMap<>();

    /** Points a turret at the task's target; overrides automatic acquisition. */
    public void submit(@NonNull OcEngineAttackTask task) {
        explicitTargets.put(task.getTurretInstance().getId(), task.getTarget());
    }

    @Override
    public @NonNull String name() {
        return "combat";
    }

    @Override
    public int order() {
        return 400;
    }

    @Override
    public void tick(@NonNull OcEngine engine) {
        for (OcEngineDimension dimension : engine.dimensions()) {
            List<OcEngineChunk> chunks = chunksOf(dimension);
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

    /** Steps every bullet: flight time, movement, chunk re-bucket, hit detection and damage. */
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

    /** Moves the bullet into the chunk its new position belongs to. */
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

    /**
     * Damage application, ported from the old combat arithmetic: the shield absorbs first, the
     * remainder hits health with saturating subtraction, and a target at zero health is removed from
     * its chunk. Entities and buildings are both legitimate targets.
     */
    private void hit(@NonNull OcEngineChunk chunk, @NonNull OcEngineBulletInstance bullet) {
        Natural damage = OcEngineAmounts.natural(bullet.getType().getDamage());
        OcEngineEntityInstance entityTarget = nearestEntityTarget(chunk, bullet);
        if (entityTarget != null) {
            applyDamage(entityTarget, damage);
            OcEngineChunkAccess.removeBullet(chunk, bullet);
            return;
        }
        OcEngineBuildingInstance buildingTarget = buildingUnder(chunk, bullet.getX(), bullet.getY(),
                bullet.getShooterId());
        if (buildingTarget != null) {
            applyDamage(buildingTarget, damage);
            OcEngineChunkAccess.removeBullet(chunk, bullet);
        }
    }

    /** The nearest entity the bullet overlaps, excluding the shooter and entities inside carriers. */
    private OcEngineEntityInstance nearestEntityTarget(@NonNull OcEngineChunk chunk,
            @NonNull OcEngineBulletInstance bullet) {
        OcEngineEntityInstance best = null;
        double bestDistance = Double.MAX_VALUE;
        for (OcEngineEntityInstance candidate : OcEngineChunkAccess.entitiesIn(chunk)) {
            if (candidate.getId().equals(bullet.getShooterId())) {
                continue;
            }
            double dx = candidate.getX() - bullet.getX();
            double dy = candidate.getY() - bullet.getY();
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

    /** Whether the bullet overlaps the building footprint rectangle. */
    private OcEngineBuildingInstance buildingUnder(@NonNull OcEngineChunk chunk, double x, double y,
            String shooterId) {
        for (OcEngineApiBuildingInstance raw : chunk.getBuildings()) {
            if (!(raw instanceof OcEngineBuildingInstance building)) {
                continue;
            }
            if (building.getId().equals(shooterId)) {
                continue;
            }
            double centerX = building.getX() + building.getType().getWidth() / 2d;
            double centerY = building.getY() + building.getType().getHeight() / 2d;
            if (Math.abs(x - centerX) <= building.getType().getWidth() / 2d
                    && Math.abs(y - centerY) <= building.getType().getHeight() / 2d) {
                return building;
            }
        }
        return null;
    }

    private void applyDamage(@NonNull OcEngineEntityInstance victim, @NonNull Natural damage) {
        Natural shield = OcEngineAmounts.natural(victim.getShield());
        Natural absorbed = shield.min(damage);
        Natural remainder = damage.subtractClamped(absorbed);
        victim.setShield(shield.subtractClamped(absorbed));
        Natural health = OcEngineAmounts.natural(victim.getHealth()).subtractClamped(remainder);
        victim.setHealth(health);
        if (health.isZero()) {
            removeFromWorld(victim);
        }
    }

    private void applyDamage(@NonNull OcEngineBuildingInstance victim, @NonNull Natural damage) {
        Natural shield = OcEngineAmounts.natural(victim.getShield());
        Natural absorbed = shield.min(damage);
        Natural remainder = damage.subtractClamped(absorbed);
        victim.setShield(shield.subtractClamped(absorbed));
        Natural health = OcEngineAmounts.natural(victim.getHealth()).subtractClamped(remainder);
        victim.setHealth(health);
        if (health.isZero()) {
            OcEngineChunk chunk = victim.getChunk();
            if (chunk != null) {
                chunk.getBuildings().remove(victim);
                victim.setChunk(null);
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

    /**
     * Anti bullet batteries: the nearest bullet within range is destroyed when the battery's power
     * covers the bullet's power requirement, which is then subtracted; the regeneration phase
     * recharges the battery.
     */
    private void interceptBullets(@NonNull OcEngineChunk chunk) {
        List<OcEngineEntityInstance> entities = OcEngineChunkAccess.entitiesIn(chunk);
        for (OcEngineEntityInstance entity : entities) {
            for (io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBulletInstance battery : entity.getAntiBullet()) {
                intercept(chunk, entity.getX(), entity.getY(), battery);
            }
        }
        for (OcEngineApiBuildingInstance raw : chunk.getBuildings()) {
            if (!(raw instanceof OcEngineBuildingInstance building)) {
                continue;
            }
            for (io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBulletInstance battery : building.getAntiBullet()) {
                intercept(chunk, building.getX() + 0.5d, building.getY() + 0.5d, battery);
            }
        }
    }

    private void intercept(@NonNull OcEngineChunk chunk, double centerX, double centerY,
            @NonNull io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBulletInstance battery) {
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
        Natural needed = OcEngineAmounts.natural(target.getType().getPowerNeededToDestroy());
        if (OcEngineAmounts.atLeast(battery.getCurrentPower(), needed)) {
            OcEngineChunkAccess.removeBullet(chunk, target);
            battery.setCurrentPower(OcEngineAmounts.subtractClamped(battery.getCurrentPower(), needed));
        }
    }

    /**
     * Turrets: cool down, resolve the target (explicit task target first, then the nearest entity in
     * the derived range {@code lifespan * speed}) and fire a bullet instance into the owner's chunk.
     */
    private void stepTurrets(@NonNull OcEngine engine, @NonNull OcEngineChunk chunk) {
        List<OcEngineEntityInstance> entities = OcEngineChunkAccess.entitiesIn(chunk);
        for (OcEngineEntityInstance entity : entities) {
            for (OcEngineApiTurretInstance turret : entity.getTurrets()) {
                stepTurret(engine, turret, entity.getX(), entity.getY(), entity.getId(), chunk);
            }
        }
        for (OcEngineApiBuildingInstance raw : chunk.getBuildings()) {
            if (!(raw instanceof OcEngineBuildingInstance building)) {
                continue;
            }
            for (OcEngineApiTurretInstance turret : building.getTurrets()) {
                stepTurret(engine, turret, building.getX() + building.getType().getWidth() / 2d,
                        building.getY() + building.getType().getHeight() / 2d, building.getId(),
                        chunk);
            }
        }
    }

    private void stepTurret(@NonNull OcEngine engine, @NonNull OcEngineApiTurretInstance turret,
            double centerX, double centerY, @NonNull String ownerId, @NonNull OcEngineChunk chunk) {
        turret.setTicksSinceAttack(turret.getTicksSinceAttack() + 1);
        OcEngineEntityInstance target = resolveTarget(turret, centerX, centerY, ownerId, chunk);
        if (target == null) {
            return;
        }
        double dx = target.getX() - centerX;
        double dy = target.getY() - centerY;
        if (dx * dx + dy * dy > 1e-12d) {
            turret.setRotation(OcEngineMovementSystem.rotationOf(dx, dy));
        }
        if (turret.getTicksSinceAttack() < Math.max(1, turret.getType().getTicksPerAttack())) {
            return;
        }
        fire(engine, chunk, turret, centerX, centerY, ownerId, dx, dy);
    }

    /**
     * Target resolution: the explicit attack task target when it is a live entity, otherwise the
     * nearest entity within the derived range, excluding the turret's own carrier. Explicit targets
     * that died are cleared so they do not linger.
     */
    private OcEngineEntityInstance resolveTarget(@NonNull OcEngineApiTurretInstance turret,
            double centerX, double centerY, @NonNull String ownerId, @NonNull OcEngineChunk chunk) {
        OcEngineApiInstanceAncestor<?> explicit = explicitTargets.get(turret.getId());
        if (explicit instanceof OcEngineEntityInstance entity) {
            if (entity.getChunk() != null && entity.getHealth().toLongSaturated() > 0) {
                return entity;
            }
            explicitTargets.remove(turret.getId());
        } else if (explicit instanceof OcEngineBuildingInstance building) {
            if (building.getChunk() == null || building.getHealth().toLongSaturated() == 0) {
                explicitTargets.remove(turret.getId());
            }
        }
        return nearestAcquisition(turret, centerX, centerY, ownerId, chunk);
    }

    /** The nearest entity within the derived range by squared distance, id as tie breaker. */
    private OcEngineEntityInstance nearestAcquisition(@NonNull OcEngineApiTurretInstance turret,
            double centerX, double centerY, @NonNull String ownerId, @NonNull OcEngineChunk chunk) {
        double range = turret.getType().getBullet().getLifespan()
                * turret.getType().getBullet().getSpeed();
        OcEngineEntityInstance best = null;
        double bestDistance = Double.MAX_VALUE;
        for (OcEngineEntityInstance candidate : OcEngineChunkAccess.entitiesIn(chunk)) {
            if (candidate.getId().equals(ownerId)) {
                continue;
            }
            double dx = candidate.getX() - centerX;
            double dy = candidate.getY() - centerY;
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

    /** Spawns the bullet and resets the cooldown; the bullet flies in the turret's chunk. */
    private void fire(@NonNull OcEngine engine, @NonNull OcEngineChunk chunk,
            @NonNull OcEngineApiTurretInstance turret, double centerX, double centerY,
            @NonNull String ownerId, double dx, double dy) {
        OcEngineBulletInstance bullet = new OcEngineBulletInstance(engine.nextInstanceId(),
                (io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet) turret.getType().getBullet());
        bullet.setX(centerX);
        bullet.setY(centerY);
        bullet.setRotation(OcEngineMovementSystem.rotationOf(dx, dy));
        bullet.setShooterId(ownerId);
        OcEngineChunkAccess.addBullet(chunk, bullet);
        turret.setTicksSinceAttack(0);
    }

    @NonNull
    private List<OcEngineChunk> chunksOf(@NonNull OcEngineDimension dimension) {
        List<OcEngineChunk> chunks = new java.util.ArrayList<>();
        for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
            if (raw instanceof OcEngineChunk chunk) {
                chunks.add(chunk);
            }
        }
        return chunks;
    }
}
