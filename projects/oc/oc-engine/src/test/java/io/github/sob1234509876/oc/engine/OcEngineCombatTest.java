package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.engine.api.gt.turret.OcEngineAntiBulletInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBullet;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBulletInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurretInstance;
import io.github.sob1234509876.oc.engine.gt.team.OcEngineTeams;
import io.github.sob1234509876.oc.engine.order.OcEngineAttackOrder;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.engine.sim.OcEngineCombatSystem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Combat system: turret cooldown, bullet flight (homing on the resolved target, straight fallback
// when the target is gone) and hit application (shield first), anti bullet interception and the
// attack order chase (march to the target, free fire on the way, complete on target death).
// Bullet speed is one tile per tick in this suite, so the flight math stays readable. One
// behaviour group per @Test.
class OcEngineCombatTest {

    @Test
    @DisplayName("炮塔转速受限：追踪目标按 rotationSpeed 逐 tick 积分，首 tick 后未对准")
    void limitedTurretRotationSpeedTracksOverSeveralTicks() {
        OcEngine engine = OcEngineTestSupport.engine(20L);
        var gunnerType = OcEngineTestSupport.entity("slow-turret");
        gunnerType.setTeam(OcEngineTeams.ENEMY);
        var turretType = OcEngineTestSupport.turret(
                OcEngineTestSupport.bullet(3L, 20L, 1d, 4L), 5);
        turretType.setRotationSpeed(1d / 8d);
        gunnerType.getTurrets().add(turretType);
        OcEngineEntityInstance attacker = OcEngineInstances.spawn(engine, gunnerType,
                OcEngineTestSupport.dimension(engine), 5L, 5L);
        // The victim sits due south: a quarter-circle turn from the turret's initial east facing.
        OcEngineInstances.spawn(engine, OcEngineTestSupport.entity("victim"),
                OcEngineTestSupport.dimension(engine), 5L, 9L);

        engine.tick();
        var turret = (OcEngineTurretInstance) attacker.getTurrets().get(0);
        assertEquals(0.125d, turret.getRotation(), 1e-9,
                "the first tick turned exactly one rotationSpeed step, not the full quarter");
        engine.tick();
        assertEquals(0.25d, turret.getRotation(), 1e-9, "the second tick completes the turn");
    }

    private static OcEngineEntityInstance gunner(OcEngine engine, long tileX, long tileY) {
        // The enemy team judges every non enemy camp hostile, so the gunner's acquisition, its
        // direct hits and its splash all land on the default neutral bystander rigs below.
        OcEngineEntity type = OcEngineTestSupport.entity("gunner");
        type.setTeam(OcEngineTeams.ENEMY);
        type.getTurrets().add(OcEngineTestSupport.turret(OcEngineTestSupport.bullet(3L, 20L, 1d, 4L), 5));
        return OcEngineInstances.spawn(engine, type, OcEngineTestSupport.dimension(engine), tileX, tileY);
    }

    // A shell with a splash share: direct damage on the struck entity, splash inside the radius
    // around the impact point (radius 0 keeps the splash off entirely).
    private static OcEngineBullet splashShell(long direct, long splash, double radius) {
        OcEngineBullet shell = OcEngineTestSupport.bullet(direct, 20L, 1d, 4L);
        shell.setSplashDamage(OcEngineAmounts.natural(splash));
        shell.setSplashRadius(radius);
        return shell;
    }

    // Stamps the tiles up to the given coordinate walkable, so chases stay on open ground.
    private static void stampGrass(OcEngineDimension dimension, long maxTileX, long maxTileY) {
        OcEngineTile grass = new OcEngineTile("grass", "test grass", 0L, "#5a9e4b");
        for (long cx = 0L; cx <= Math.floorDiv(maxTileX, OcEngineChunk.DEFAULT_WIDTH); cx++) {
            for (long cy = 0L; cy <= Math.floorDiv(maxTileY, OcEngineChunk.DEFAULT_HEIGHT); cy++) {
                OcEngineChunk stamped = dimension.loadChunk(cx, cy);
                for (int ty = 0; ty < OcEngineChunk.DEFAULT_HEIGHT; ty++) {
                    for (int tx = 0; tx < OcEngineChunk.DEFAULT_WIDTH; tx++) {
                        stamped.setTile(tx, ty, grass);
                    }
                }
            }
        }
    }

    @Test
    @DisplayName("炮塔按 ticksPerAttack 冷却：第 5 tick 开火，第 10 tick 前不再开火")
    void turretFiresOnItsCooldown() {
        OcEngine engine = OcEngineTestSupport.engine(1L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance attacker = gunner(engine, 10L, 10L);
        OcEngineInstances.spawn(engine, OcEngineTestSupport.entity("target"), dimension, 13L, 10L);
        OcEngineTurretInstance turret =
                (OcEngineTurretInstance) attacker.getTurrets().get(0);
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);

        for (int i = 0; i < 5; i++) {
            engine.tick();
        }
        assertEquals(0, turret.getTicksSinceAttack(), "the turret just fired");
        assertEquals(1, OcEngineChunkAccess.bulletsIn(chunk).size(), "one bullet in flight");

        // Three tiles of flight at one tile per tick: the shell contacts the target on tick 8
        // (contact frame) and the hit settles on tick 9, inside this four tick window.
        for (int i = 0; i < 4; i++) {
            engine.tick();
        }
        assertEquals(4, turret.getTicksSinceAttack(), "no second shot before the cooldown elapses");
        assertEquals(0, OcEngineChunkAccess.bulletsIn(chunk).size(),
                "the first bullet hit and no second one was fired yet");
    }

    @Test
    @DisplayName("子弹命中：先扣盾再扣血（subtractClamped）")
    void bulletDamageHitsShieldFirstThenHealth() {
        OcEngine engine = OcEngineTestSupport.engine(2L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        gunner(engine, 10L, 10L);
        OcEngineEntity victimType = OcEngineTestSupport.entity("victim");
        victimType.setMaxShield(OcEngineAmounts.natural(2L));
        victimType.setMaxHealth(OcEngineAmounts.natural(10L));
        OcEngineEntityInstance victim = OcEngineInstances.spawn(engine, victimType, dimension, 13L, 10L);

        // Tick 5: shot; ticks 6-8: three tiles of flight; tick 8 stops on the contact point and
        // reports it, tick 9 settles the hit.
        for (int i = 0; i < 8; i++) {
            engine.tick();
        }
        assertEquals(1, OcEngineTestSupport.bulletCount(engine),
                "the contact frame is out and the shell waits for settlement");
        OcEngineTestSupport.assertAmount(2L, victim.getShield(),
                "no damage before the contact settles");
        OcEngineTestSupport.assertAmount(10L, victim.getHealth());
        engine.tick();
        OcEngineTestSupport.assertAmount(0L, victim.getShield());
        OcEngineTestSupport.assertAmount(9L, victim.getHealth());
    }

    @Test
    @DisplayName("反导拦截：范围内子弹被摧毁并消耗 currentPower，受保护实体不掉血")
    void antiBulletInterceptsAndSpendsPower() {
        OcEngine engine = OcEngineTestSupport.engine(3L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        gunner(engine, 10L, 10L);
        OcEngineEntity defType = OcEngineTestSupport.entity("defended");
        defType.getAntiBullet().add(OcEngineTestSupport.antiBullet(5d, 10L));
        OcEngineEntityInstance defender = OcEngineInstances.spawn(engine, defType, dimension, 13L, 10L);
        OcEngineAntiBulletInstance battery =
                defender.getAntiBullet().get(0);

        // Tick 5: shot; tick 6: one tile of flight, then the battery intercepts within its range.
        for (int i = 0; i < 6; i++) {
            engine.tick();
        }
        assertEquals(0, OcEngineTestSupport.bulletCount(engine), "the shell was intercepted");
        OcEngineTestSupport.assertAmount(6L, battery.getCurrentPower());
        OcEngineTestSupport.assertAmount(10L, defender.getHealth());
    }

    @Test
    @DisplayName("攻击订单追击：行军途中自由开火打沿途敌人，但不改追击；目标死亡订单完成")
    void attackOrderChasesWhileFreeFiringOnTheWay() {
        OcEngine engine = OcEngineTestSupport.engine(4L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 16L, 14L);
        // Heavy shell: one hit kills. The slow march keeps the bystander the nearest target of
        // the first shot, so the free fire proof is readable. The chaser fights for the enemy
        // team: the neutral bystanders are its enemies under the shooter side camp rule.
        OcEngineEntity chaserType = OcEngineTestSupport.entity("chaser");
        chaserType.setTeam(OcEngineTeams.ENEMY);
        chaserType.setMaxSpeed(0.3d);
        // A reach of 2.2 tiles: the chase stops once the target enters weapon range (the target
        // starts 3.5 tiles out, so the march happens), and the stop lands the chaser due north of
        // the bystander, on its bullet line.
        OcEngineTurret chaserTurret = OcEngineTestSupport.turret(
                OcEngineTestSupport.bullet(10L, 20L, 1d, 4L), 5);
        chaserTurret.setRange(2.2d);
        chaserType.getTurrets().add(chaserTurret);
        OcEngineEntityInstance attacker = OcEngineInstances.spawn(engine, chaserType, dimension,
                10L, 10L);
        OcEngineEntityInstance bystander = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("bystander"), dimension, 12L, 12L);
        OcEngineEntityInstance farVictim = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("far"), dimension, 14L, 10L);
        attacker.getOrderQueue().offer(new OcEngineAttackOrder("test", farVictim));

        // The chase marches the attacker towards the far victim while the turret free fires on
        // the nearest enemy — the bystander met on the way, never switching the chase to it.
        for (int i = 0; i < 4; i++) {
            engine.tick();
        }
        assertTrue(attacker.getLocation().getX() > 10.5d,
                "the chase marched towards the target, at "
                        + attacker.getLocation().getX() + "," + attacker.getLocation().getY());
        for (int i = 0; i < 21; i++) {
            engine.tick();
        }
        assertTrue(OcEngineAmounts.lessThan(bystander.getHealth(), OcEngineAmounts.natural(10L))
                        || bystander.getChunk() == null,
                "the free fire hit the enemy met on the way: bystander at "
                        + bystander.getHealth());
        assertNull(farVictim.getChunk(), "the chase target died");
        assertTrue(attacker.getOrderQueue().getCurrent().get().isEmpty(),
                "target death completed the attack order");
    }

    @Test
    @DisplayName("射程边缘：lifespan * speed 恰好等于射程时，最远一格的目标也能被打中")
    void aTargetOnTheOuterEdgeOfTheRangeIsHit() {
        OcEngine engine = OcEngineTestSupport.engine(38L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 16L, 14L);
        // A claw-like weapon: lifespan 3, speed 1 -> derived range 3 and a shell that flies
        // exactly 3 tiles. The victim stands 3.0 tiles away, the very last tile the shell reaches.
        OcEngineEntity shooterType = OcEngineTestSupport.entity("clawer");
        shooterType.setTeam(OcEngineTeams.ENEMY);
        OcEngineTurret claw = OcEngineTestSupport.turret(
                OcEngineTestSupport.bullet(10L, 3L, 1d, 4L), 1);
        shooterType.getTurrets().add(claw);
        OcEngineEntityInstance shooter = OcEngineInstances.spawn(engine, shooterType, dimension,
                10L, 10L);
        OcEngineEntityInstance victim = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("victim"), dimension, 13L, 10L);

        for (int i = 0; i < 20; i++) {
            engine.tick();
            if (OcEngineAmounts.natural(victim.getHealth()).isZero())
                break;
        }
        assertTrue(victim.getChunk() == null
                        || OcEngineAmounts.lessThan(victim.getHealth(), OcEngineAmounts.natural(10L)),
                "the edge target took the claw hit: health " + victim.getHealth());
        assertTrue(shooter.getLocation().getX() < 10.6d, "the shooter held at range");
    }

    @Test
    @DisplayName("超出派生射程（lifespan * speed）的目标不会被索敌开火")
    void outOfRangeTargetsAreIgnored() {
        OcEngine engine = OcEngineTestSupport.engine(5L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance attacker = gunner(engine, 10L, 10L);
        OcEngineEntityInstance far = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("distant"), dimension, 12L, 60L);
        engine.tick();
        engine.tick();
        engine.tick();
        assertEquals(0, OcEngineTestSupport.bulletCount(engine), "out of range: nothing fired");
        OcEngineTestSupport.assertAmount(10L, far.getHealth());
        assertNotNull(far.getChunk());
    }

    @Test
    @DisplayName("攻击建筑：接触前行军，接触后每 tick 掉血；血零后从 TileInstance 摘除、订单完成")
    void attackOrderBattersABuildingDownAndCompletes() {
        OcEngine engine = OcEngineTestSupport.engine(6L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 16L, 14L);
        // One turret whose shell carries the battering damage; no entity around, so the turret
        // itself never fires — every point of damage below came from the contact assault.
        OcEngineEntity ramType = OcEngineTestSupport.entity("ram");
        // The ram's reach is the close radius itself: the contact ticks below count the march
        // up to the footprint (a weapon of any longer reach would stop the ram short of it).
        OcEngineTurret ramTurret = OcEngineTestSupport.turret(
                OcEngineTestSupport.bullet(3L, 20L, 1d, 4L), 5);
        ramTurret.setRange(0.75d);
        ramType.getTurrets().add(ramTurret);
        OcEngineEntityInstance ram = OcEngineInstances.spawn(engine, ramType, dimension,
                10L, 10L);
        OcEngineBuilding towerType = OcEngineTestSupport.building("tower", 2, 2);
        towerType.setMaxHealth(OcEngineAmounts.natural(9L));
        OcEngineBuildingInstance tower = OcEngineInstances.instantiate(engine, towerType);
        tower.setLocation(new OcEngineLocation(dimension, 13L, 10L));
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        chunk.placeBuilding(tower);
        ram.getOrderQueue().offer(new OcEngineAttackOrder("test", tower));

        // The first tick only promotes (combat runs before the order progress system in the
        // pipeline); two march ticks then bring the ram into the footprint contact range.
        engine.tick();
        engine.tick();
        engine.tick();
        OcEngineTestSupport.assertAmount(9L, tower.getHealth());
        engine.tick();
        OcEngineTestSupport.assertAmount(6L, tower.getHealth());
        assertEquals(0, OcEngineTestSupport.bulletCount(engine),
                "the assault damage is direct, no bullets involved");
        // Two more blows bring the tower down; the damage path lifts it off the anchor tile.
        engine.tick();
        engine.tick();
        assertNull(tower.getChunk(), "the dead building is off its chunk");
        assertTrue(chunk.getTileInstance(13, 10).getBuilding().isEmpty(),
                "the building was lifted off the anchor TileInstance");
        assertTrue(ram.getOrderQueue().getCurrent().get().isEmpty(),
                "building death completed the attack order");
    }

    @Test
    @DisplayName("朝向归属：实体保持移动朝向不动，炮塔转向目标")
    void entityKeepsItsHeadingWhileTheTurretTracksTheTarget() {
        OcEngine engine = OcEngineTestSupport.engine(7L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance attacker = gunner(engine, 10L, 10L);
        // The target stands due north: the barrel has to take a quarter turn, while the body
        // stays where its heading is because combat never writes entity rotation.
        OcEngineInstances.spawn(engine, OcEngineTestSupport.entity("target"), dimension,
                10L, 13L);
        OcEngineTurretInstance turret = (OcEngineTurretInstance) attacker.getTurrets().get(0);

        for (int i = 0; i < 5; i++) {
            engine.tick();
        }
        assertEquals(0.25d, turret.getRotation(), 1e-9d, "the turret tracks the target");
        assertEquals(0d, attacker.getRotation(), 1e-9d, "the body keeps its movement heading");
    }

    @Test
    @DisplayName("溅射伤害：默认零有理数，可按弹种配置")
    void splashDamageDefaultsToZeroAndIsConfigurable() {
        OcEngineBullet shell = OcEngineTestSupport.bullet(3L, 20L, 1d, 4L);
        assertTrue(shell.getSplashDamage().isZero(),
                "no splash unless the shell is configured for it");
        shell.setSplashDamage(OcGggBigIntegerNumber.of(BigInteger.TWO));
        assertEquals(0, shell.getSplashDamage().compareTo(OcGggBigIntegerNumber.of(BigInteger.TWO)),
                "the configured splash fraction sticks");
    }

    // The splash shell flight: cooldown 5 fires on tick 5, four ticks of flight take the shell to
    // contact on tick 9, and the hit settles on tick 10. That same tick 10 the cooldown fires the
    // second shell at the muzzle, so tests asserting bulletCount after the settle see that fresh
    // shot (the first one is gone); health and splash assertions belong to the settled first shell.
    private static final int SPLASH_HIT_TICKS = 10;

    @Test
    @DisplayName("溅射结算：命中点周围射手之敌按 floor(splash·(1−(d/r)²)) 掉血，直击目标不重复吃溅射")
    void splashStrikesTheShooterEnemiesAroundTheImpactWithSquaredFalloff() {
        OcEngine engine = OcEngineTestSupport.engine(8L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        // Enemy shooter, ally strike target with two ally bystanders inside the splash radius
        // (exactly d = 0.5 and d = 1.5 of the impact point) and one outside it (d = 2.5 > r = 2).
        // The shell: direct 3, splash 8 — expected shares floor(8 * 0.9375) = 7 and
        // floor(8 * 0.4375) = 3.
        OcEngineEntity shooterType = OcEngineTestSupport.entity("howitzer");
        shooterType.setTeam(OcEngineTeams.ENEMY);
        shooterType.getTurrets().add(OcEngineTestSupport.turret(splashShell(3L, 8L, 2d), 5));
        OcEngineEntityInstance shooter = OcEngineInstances.spawn(engine, shooterType, dimension,
                10L, 10L);
        OcEngineEntity allyType = OcEngineTestSupport.entity("ally");
        allyType.setTeam(OcEngineTeams.ALLY);
        OcEngineEntityInstance target = OcEngineInstances.spawn(engine, allyType, dimension,
                14L, 10L);
        OcEngineEntityInstance close = OcEngineInstances.spawn(engine, allyType, dimension,
                15L, 10L);
        close.setLocation(new OcEnginePreciseLocation(dimension, 15.0d, 10.5d));
        OcEngineEntityInstance mid = OcEngineInstances.spawn(engine, allyType, dimension,
                16L, 10L);
        mid.setLocation(new OcEnginePreciseLocation(dimension, 16.0d, 10.5d));
        OcEngineEntityInstance beyond = OcEngineInstances.spawn(engine, allyType, dimension,
                17L, 10L);
        beyond.setLocation(new OcEnginePreciseLocation(dimension, 17.0d, 10.5d));

        for (int i = 0; i < SPLASH_HIT_TICKS; i++) {
            engine.tick();
        }
        // Tick 10: the first shell settles; the cooldown fires the second shell at the muzzle in
        // the same tick, so the one remaining bullet is that fresh shot.
        assertEquals(1, OcEngineTestSupport.bulletCount(engine),
                "the first shell settled; the fresh second shell is at the muzzle");
        var fresh = OcEngineChunkAccess.bulletsIn(dimension.loadChunk(0L, 0L)).get(0);
        assertEquals(10.5d, fresh.getX(), 1e-9, "the remaining bullet is the second shot at the muzzle");
        assertEquals(10.5d, fresh.getY(), 1e-9);
        OcEngineTestSupport.assertAmount(7L, target.getHealth(),
                "direct 3 only: the struck entity takes no splash on top (d=0 would add 8)");
        OcEngineTestSupport.assertAmount(3L, close.getHealth(),
                "floor(8 * (1 - (0.5/2)^2)) = floor(7.5) = 7 splash");
        OcEngineTestSupport.assertAmount(7L, mid.getHealth(),
                "floor(8 * (1 - (1.5/2)^2)) = floor(3.5) = 3 splash");
        OcEngineTestSupport.assertAmount(10L, beyond.getHealth(),
                "d = 2.5 sits outside the radius 2: untouched");
        OcEngineTestSupport.assertAmount(10L, shooter.getHealth(),
                "the shooter never splashes itself");
    }

    @Test
    @DisplayName("溅射方向修正：射手同营旁观者零伤害（undead 子弹不炸自己阵营），打击目标阵营吃衰减溅射")
    void splashSparesTheShooterCampAndStrikesTheStrikeTargetCamp() {
        OcEngine engine = OcEngineTestSupport.engine(9L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        // The mirrored rig: the shooter fires from the enemy side at an ally strike target; the
        // shooter camp bystander inside the splash radius is spared because the camp judgment
        // runs from the shooter's side (enemy team vs its own camp is never hostile) — under the
        // old victim-judges ally direction the absolute ally bystander soaked the splash.
        OcEngineEntity shooterType = OcEngineTestSupport.entity("raider");
        shooterType.setTeam(OcEngineTeams.ENEMY);
        shooterType.getTurrets().add(OcEngineTestSupport.turret(splashShell(3L, 8L, 2d), 5));
        OcEngineEntityInstance shooter = OcEngineInstances.spawn(engine, shooterType, dimension,
                10L, 10L);
        OcEngineEntity officerType = OcEngineTestSupport.entity("officer");
        officerType.setTeam(OcEngineTeams.ALLY);
        OcEngineEntityInstance target = OcEngineInstances.spawn(engine, officerType, dimension,
                14L, 10L);
        OcEngineEntity wingmanType = OcEngineTestSupport.entity("wingman");
        wingmanType.setTeam(OcEngineTeams.ENEMY);
        OcEngineEntityInstance bystander = OcEngineInstances.spawn(engine, wingmanType, dimension,
                15L, 10L);
        bystander.setLocation(new OcEnginePreciseLocation(dimension, 15.0d, 10.5d));

        for (int i = 0; i < SPLASH_HIT_TICKS; i++) {
            engine.tick();
        }
        OcEngineTestSupport.assertAmount(7L, target.getHealth(),
                "the strike target took the direct damage");
        OcEngineTestSupport.assertAmount(10L, bystander.getHealth(),
                "the shooter camp bystander inside the radius took no splash");
        OcEngineTestSupport.assertAmount(10L, shooter.getHealth(),
                "the shooter never splashes itself");
    }

    @Test
    @DisplayName("绝对盟友射手：不树敌的阵营溅射不伤任何旁观者（ALLY 单位零伤害），直击伤害照常落在建筑上")
    void anAbsoluteAllyShooterSplashesNobody() {
        OcEngine engine = OcEngineTestSupport.engine(10L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        // The ally shooter judges no camp hostile, so its shell acquires nothing on its own and
        // its splash share has no victims at all — the ALLY and enemy bystanders around the
        // burst stay untouched. The shot itself is armed on the explicit turret target and the
        // shell consumes itself on the building blocking the flight path (buildings carry no
        // camp filter), which is what resolves the splash at all.
        OcEngineEntity shooterType = OcEngineTestSupport.entity("howitzer");
        shooterType.setTeam(OcEngineTeams.ALLY);
        shooterType.getTurrets().add(OcEngineTestSupport.turret(splashShell(3L, 8L, 2d), 5));
        OcEngineEntityInstance shooter = OcEngineInstances.spawn(engine, shooterType, dimension,
                10L, 10L);
        OcEngineBuilding towerType = OcEngineTestSupport.building("tower", 1, 1);
        OcEngineBuildingInstance tower = OcEngineInstances.instantiate(engine, towerType);
        tower.setLocation(new OcEngineLocation(dimension, 14L, 10L));
        dimension.loadChunk(0L, 0L).placeBuilding(tower);
        OcEngineEntity allyType = OcEngineTestSupport.entity("ally");
        allyType.setTeam(OcEngineTeams.ALLY);
        OcEngineEntityInstance bystander = OcEngineInstances.spawn(engine, allyType, dimension,
                16L, 10L);
        bystander.setLocation(new OcEnginePreciseLocation(dimension, 16.0d, 10.5d));
        OcEngineEntity enemyType = OcEngineTestSupport.entity("enemy");
        enemyType.setTeam(OcEngineTeams.ENEMY);
        OcEngineEntityInstance hostile = OcEngineInstances.spawn(engine, enemyType, dimension,
                15L, 10L);
        hostile.setLocation(new OcEnginePreciseLocation(dimension, 15.0d, 10.5d));
        shooter.getTurrets().get(0).setTarget(bystander);

        for (int i = 0; i < SPLASH_HIT_TICKS; i++) {
            engine.tick();
        }
        // Tick 10: the first shell settles on the building; the cooldown just fired a second shell
        // at the muzzle, so the single remaining bullet is that fresh shot.
        assertEquals(1, OcEngineTestSupport.bulletCount(engine), "the first shell settled on the building");
        var fresh = OcEngineChunkAccess.bulletsIn(dimension.loadChunk(0L, 0L)).get(0);
        assertEquals(10.5d, fresh.getX(), 1e-9, "the remaining bullet is the second shot at the muzzle");
        assertEquals(10.5d, fresh.getY(), 1e-9);
        OcEngineTestSupport.assertAmount(47L, tower.getHealth(),
                "direct 3 landed on the building, resolving the splash share");
        OcEngineTestSupport.assertAmount(10L, bystander.getHealth(),
                "the ALLY camp bystander at d = 1.5 took zero splash");
        OcEngineTestSupport.assertAmount(10L, hostile.getHealth(),
                "no camp is hostile to the absolute ally shooter: zero splash either way");
    }

    @Test
    @DisplayName("splashRadius=0：即使配置了 splashDamage 也不产生溅射")
    void zeroSplashRadiusDisablesTheSplashShare() {
        OcEngine engine = OcEngineTestSupport.engine(12L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        // The falloff rig's shell with radius 0: the splash damage value alone never resolves.
        OcEngineEntity shooterType = OcEngineTestSupport.entity("howitzer");
        shooterType.setTeam(OcEngineTeams.ENEMY);
        shooterType.getTurrets().add(OcEngineTestSupport.turret(splashShell(3L, 8L, 0d), 5));
        OcEngineInstances.spawn(engine, shooterType, dimension, 10L, 10L);
        OcEngineEntity allyType = OcEngineTestSupport.entity("ally");
        allyType.setTeam(OcEngineTeams.ALLY);
        OcEngineEntityInstance target = OcEngineInstances.spawn(engine, allyType, dimension,
                14L, 10L);
        OcEngineEntityInstance close = OcEngineInstances.spawn(engine, allyType, dimension,
                15L, 10L);
        close.setLocation(new OcEnginePreciseLocation(dimension, 15.0d, 10.5d));
        OcEngineEntityInstance mid = OcEngineInstances.spawn(engine, allyType, dimension,
                16L, 10L);
        mid.setLocation(new OcEnginePreciseLocation(dimension, 16.0d, 10.5d));

        for (int i = 0; i < SPLASH_HIT_TICKS; i++) {
            engine.tick();
        }
        OcEngineTestSupport.assertAmount(7L, target.getHealth(), "direct hit only");
        OcEngineTestSupport.assertAmount(10L, close.getHealth(),
                "inside where a radius would reach: still no splash");
        OcEngineTestSupport.assertAmount(10L, mid.getHealth(), "no splash without a radius");
    }

    @Test
    @DisplayName("炮塔索敌阵营过滤：同营单位在射程不开火，异营单位进入立即开火")
    void turretsIgnoreSameCampCandidatesAndFireOnEnemies() {
        OcEngine engine = OcEngineTestSupport.engine(13L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        // The enemy camp pair: the gunner stands next to a walker of its own camp — the
        // acquisition filter rejects it (an absolute enemy team allies with itself alone), so
        // no shell flies. An other-camp body stepping into the same range is judged hostile
        // and the gun opens fire.
        OcEngineEntity postType = OcEngineTestSupport.entity("post");
        postType.setTeam(OcEngineTeams.ENEMY);
        postType.getTurrets().add(OcEngineTestSupport.turret(
                OcEngineTestSupport.bullet(3L, 20L, 1d, 4L), 5));
        OcEngineEntityInstance post = OcEngineInstances.spawn(engine, postType, dimension,
                10L, 10L);
        OcEngineEntity friendlyType = OcEngineTestSupport.entity("friendly");
        friendlyType.setTeam(OcEngineTeams.ENEMY);
        OcEngineInstances.spawn(engine, friendlyType, dimension, 13L, 10L);
        OcEngineEntity hostileType = OcEngineTestSupport.entity("hostile");
        hostileType.setTeam(OcEngineTeams.ALLY);

        for (int i = 0; i < 6; i++) {
            engine.tick();
        }
        assertEquals(0, OcEngineTestSupport.bulletCount(engine),
                "same camp inside the range: no shell flies");
        OcEngineInstances.spawn(engine, hostileType, dimension, 13L, 11L);
        // Six ticks: the first shell fires, flies three tiles and hits; the cooldown then
        // elapses again and the second shell sits in flight for the assertion.
        for (int i = 0; i < 6; i++) {
            engine.tick();
        }
        assertEquals(1, OcEngineTestSupport.bulletCount(engine),
                "the enemy stepping in is acquired and fired on");
        assertNotNull(post.getChunk(), "the rig stayed alive through the exchange");
    }

    // Lays a column of rock across the stamped ground: every tile of chunk (0, 0) and (1, 0)
    // at the given x, except the gap tile — the detour a straight march cannot take.
    private static void rockWall(OcEngineDimension dimension, int wallX, int gapTileY) {
        OcEngineTile rock = new OcEngineTile("rock", "test rock", 0L, "#6b6b6b");
        for (int tileY = 0; tileY < OcEngineChunk.DEFAULT_HEIGHT; tileY++) {
            if (tileY == gapTileY) {
                continue;
            }
            dimension.loadChunk(0L, 0L).setTile(wallX, tileY, rock);
            dimension.loadChunk(1L, 0L).setTile(wallX, tileY, rock);
        }
    }

    private static double distanceTo(OcEngineEntityInstance from, OcEngineEntityInstance to) {
        double dx = to.getLocation().getX() - from.getLocation().getX();
        double dy = to.getLocation().getY() - from.getLocation().getY();
        return Math.sqrt(dx * dx + dy * dy);
    }

    @Test
    @DisplayName("攻击订单寻路：目标在石墙另一侧时绕过墙追击并击杀，而不是卡在墙前")
    void attackOrderRoutesAroundAWallToReachItsTarget() {
        OcEngine engine = OcEngineTestSupport.engine(31L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 16L, 15L);
        rockWall(dimension, 6, 15);
        OcEngineEntity chaserType = OcEngineTestSupport.entity("hunter");
        chaserType.setTeam(OcEngineTeams.ENEMY);
        chaserType.getTurrets().add(OcEngineTestSupport.turret(
                OcEngineTestSupport.bullet(10L, 20L, 1d, 4L), 5));
        OcEngineEntityInstance hunter = OcEngineInstances.spawn(engine, chaserType, dimension,
                2L, 7L);
        OcEngineEntityInstance prey = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("cornered"), dimension, 10L, 7L);
        hunter.getOrderQueue().offer(new OcEngineAttackOrder("test", prey));

        // The only way round the wall is its southern gap (tile row 15), so the hunter must
        // leave the straight line north-south by several tiles before it closes on the prey.
        double widestDetour = 0d;
        int ticks = 0;
        while (prey.getChunk() != null && ticks < 400) {
            engine.tick();
            ticks++;
            widestDetour = Math.max(widestDetour,
                    hunter.getLocation().getY() - hunter.getLocation().getX());
        }
        assertNull(prey.getChunk(), "the chase rounded the wall and killed the target, took "
                + ticks + " ticks, hunter at " + hunter.getLocation().getX() + ","
                + hunter.getLocation().getY());
        assertTrue(widestDetour > 4d, "the hunter walked around the wall, not into it");
        // The kill lands in the turret step; the chase step of the next tick completes the order.
        engine.tick();
        assertTrue(hunter.getOrderQueue().getCurrent().get().isEmpty(),
                "target death completed the attack order");
    }

    @Test
    @DisplayName("攻击建筑寻路：建筑在石墙另一侧时绕过墙进入接触范围并拆掉它")
    void attackOrderRoutesAroundAWallToBatterABuilding() {
        OcEngine engine = OcEngineTestSupport.engine(32L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 16L, 15L);
        rockWall(dimension, 6, 15);
        OcEngineEntity ramType = OcEngineTestSupport.entity("ram");
        ramType.getTurrets().add(OcEngineTestSupport.turret(
                OcEngineTestSupport.bullet(3L, 20L, 1d, 4L), 5));
        OcEngineEntityInstance ram = OcEngineInstances.spawn(engine, ramType, dimension,
                2L, 7L);
        OcEngineBuildingInstance tower = OcEngineInstances.instantiate(engine,
                OcEngineTestSupport.building("tower", 2, 2));
        tower.setLocation(new OcEngineLocation(dimension, 10L, 7L));
        dimension.loadChunk(0L, 0L).placeBuilding(tower);
        ram.getOrderQueue().offer(new OcEngineAttackOrder("test", tower));

        double widestDetour = 0d;
        int ticks = 0;
        while (tower.getChunk() != null && ticks < 400) {
            engine.tick();
            ticks++;
            widestDetour = Math.max(widestDetour,
                    ram.getLocation().getY() - ram.getLocation().getX());
        }
        assertNull(tower.getChunk(), "the ram rounded the wall and battered the tower down, took "
                + ticks + " ticks, ram at " + ram.getLocation().getX() + ","
                + ram.getLocation().getY());
        assertTrue(widestDetour > 4d, "the ram walked around the wall, not into it");
        assertTrue(ram.getOrderQueue().getCurrent().get().isEmpty(),
                "building death completed the attack order");
    }

    @Test
    @DisplayName("攻击订单隔墙不停车：目标在射程内但在石墙另一侧时绕过墙，看见目标才停下开火")
    void attackOrderRoundsAWallWhenTheTargetIsInRangeButUnseen() {
        OcEngine engine = OcEngineTestSupport.engine(34L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 16L, 15L);
        // The wall closes x = 6 except for the gap at y = 12: a target 6 tiles east is inside
        // an 8 tile range yet hidden behind the rock.
        rockWall(dimension, 6, 12);
        OcEngineEntity hunterType = OcEngineTestSupport.entity("hunter");
        // The hunter fights for the enemy team: the neutral prey is hostile to it.
        hunterType.setTeam(OcEngineTeams.ENEMY);
        OcEngineTurret hunterTurret = OcEngineTestSupport.turret(
                OcEngineTestSupport.bullet(10L, 20L, 1d, 4L), 5);
        hunterTurret.setRange(8d);
        hunterType.getTurrets().add(hunterTurret);
        OcEngineEntityInstance hunter = OcEngineInstances.spawn(engine, hunterType, dimension,
                2L, 7L);
        OcEngineEntityInstance prey = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("prey"), dimension, 8L, 7L);
        hunter.getOrderQueue().offer(new OcEngineAttackOrder("test", prey));

        double widestDetour = 0d;
        int ticks = 0;
        while (prey.getChunk() != null && ticks < 400) {
            engine.tick();
            ticks++;
            widestDetour = Math.max(widestDetour,
                    hunter.getLocation().getY() - hunter.getLocation().getX());
        }
        assertNull(prey.getChunk(), "the hunter rounded the wall and killed the prey, took "
                + ticks + " ticks, hunter at " + hunter.getLocation().getX() + ","
                + hunter.getLocation().getY());
        // The order notices the dead target on the tick after the kill (combat runs first).
        engine.tick();
        assertTrue(widestDetour > 3d, "the hunter walked around the wall instead of holding at "
                + "range distance behind it, widest detour " + widestDetour);
        assertTrue(hunter.getLocation().getX() > 6d, "the hunter ended up on the prey's side");
        assertTrue(hunter.getOrderQueue().getCurrent().get().isEmpty(),
                "target death completed the attack order");
    }

    @Test
    @DisplayName("攻击远处的目标（超出规划半径）：直线行军卡在湖边后绕过湖继续追，不原地打转")
    void attackOrderDetoursAroundALakeOnTheWayToAFarTarget() {
        OcEngine engine = OcEngineTestSupport.engine(35L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 64L, 15L);
        // A lake squarely on the line to a target 58 tiles out (beyond the 48 tile planning
        // radius, so the march starts as a straight one).
        OcEngineTile water = new OcEngineTile("water", "test water", 0L, "#3b6ea5");
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        for (int tileX = 8; tileX <= 14; tileX++) {
            for (int tileY = 4; tileY <= 10; tileY++) {
                chunk.setTile(tileX, tileY, water);
            }
        }
        OcEngineEntity hunterType = OcEngineTestSupport.entity("hunter");
        hunterType.setTeam(OcEngineTeams.ENEMY);
        OcEngineTurret hunterTurret = OcEngineTestSupport.turret(
                OcEngineTestSupport.bullet(10L, 20L, 1d, 4L), 5);
        hunterTurret.setRange(8d);
        hunterType.getTurrets().add(hunterTurret);
        OcEngineEntityInstance hunter = OcEngineInstances.spawn(engine, hunterType, dimension,
                2L, 7L);
        OcEngineEntityInstance prey = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("prey"), dimension, 60L, 7L);
        hunter.getOrderQueue().offer(new OcEngineAttackOrder("test", prey));

        double widestDetour = 0d;
        int ticks = 0;
        while (prey.getChunk() != null && ticks < 1500) {
            engine.tick();
            ticks++;
            widestDetour = Math.max(widestDetour,
                    Math.abs(hunter.getLocation().getY() - 7.5d));
        }
        engine.tick();
        assertNull(prey.getChunk(), "the hunter rounded the lake and killed the far prey, took "
                + ticks + " ticks, hunter at " + hunter.getLocation().getX() + ","
                + hunter.getLocation().getY());
        assertTrue(widestDetour > 3d, "the hunter left the straight line to round the lake, "
                + "widest detour " + widestDetour);
        assertTrue(hunter.getOrderQueue().getCurrent().get().isEmpty(),
                "target death completed the attack order");
    }

    @Test
    @DisplayName("攻击远处目标且直线上全是水：中间点向两侧扇形扫描绕过岸角，不卡在湖边")
    void attackOrderFansOutAroundAShoreToAFarTarget() {
        OcEngine engine = OcEngineTestSupport.engine(36L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 64L, 64L);
        // A bay: everything east of the left shore and north of the south shore is water. The
        // hunter stands on the left shore, the target on the south shore, and the straight line
        // between them crosses the bay for its whole length (no point on it is walkable).
        OcEngineTile water = new OcEngineTile("water", "test water", 0L, "#3b6ea5");
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        for (int tileX = 0; tileX < OcEngineChunk.DEFAULT_WIDTH; tileX++) {
            for (int tileY = 0; tileY < OcEngineChunk.DEFAULT_HEIGHT; tileY++) {
                if (tileX > 8 && tileY < 24) {
                    chunk.setTile(tileX, tileY, water);
                }
            }
        }
        OcEngineEntity hunterType = OcEngineTestSupport.entity("hunter");
        hunterType.setTeam(OcEngineTeams.ENEMY);
        OcEngineTurret hunterTurret = OcEngineTestSupport.turret(
                OcEngineTestSupport.bullet(10L, 20L, 1d, 4L), 5);
        hunterTurret.setRange(8d);
        hunterType.getTurrets().add(hunterTurret);
        OcEngineEntityInstance hunter = OcEngineInstances.spawn(engine, hunterType, dimension,
                6L, 10L);
        OcEngineEntityInstance prey = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("prey"), dimension, 54L, 30L);
        hunter.getOrderQueue().offer(new OcEngineAttackOrder("test", prey));

        int ticks = 0;
        double lowestY = hunter.getLocation().getY();
        while (prey.getChunk() != null && ticks < 1500) {
            engine.tick();
            ticks++;
            lowestY = Math.max(lowestY, hunter.getLocation().getY());
        }
        engine.tick();
        assertNull(prey.getChunk(), "the hunter walked round the bay and killed the far prey, "
                + "took " + ticks + " ticks, hunter at " + hunter.getLocation().getX() + ","
                + hunter.getLocation().getY());
        assertTrue(lowestY > 22d, "the hunter came down the left shore to the south shore, "
                + "lowest y reached " + lowestY);
        assertTrue(hunter.getOrderQueue().getCurrent().get().isEmpty(),
                "target death completed the attack order");
    }

    @Test
    @DisplayName("攻击订单走不通：目标被岩石围死、订单无超时，追击在停滞预算耗尽后自行结束")
    void attackOrderEndsWhenTheTargetIsSealedIn() {
        OcEngine engine = OcEngineTestSupport.engine(33L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 16L, 15L);
        OcEngineTile rock = new OcEngineTile("rock", "test rock", 0L, "#6b6b6b");
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        // A rock ring around the prey's tile: no route exists at all.
        for (int tileY = 6; tileY <= 8; tileY++) {
            for (int tileX = 9; tileX <= 11; tileX++) {
                if (tileX != 10 || tileY != 7) {
                    chunk.setTile(tileX, tileY, rock);
                }
            }
        }
        OcEngineEntityInstance hunter = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("hunter"), dimension, 2L, 7L);
        OcEngineEntityInstance prey = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("sealed"), dimension, 10L, 7L);
        // No timeout budget: only the walk's own stall accounting can end this order.
        hunter.getOrderQueue().offer(new OcEngineAttackOrder("test", prey, 0L));

        for (int i = 0; i < 550; i++) {
            engine.tick();
        }
        assertTrue(hunter.getOrderQueue().getCurrent().get().isPresent(),
                "inside the stall budget the order is still current");
        assertNotNull(prey.getChunk(), "the sealed prey is untouched");
        for (int i = 0; i < 150; i++) {
            engine.tick();
        }
        assertTrue(hunter.getOrderQueue().getCurrent().get().isEmpty(),
                "the wedged chase ended itself after the stall budget");
    }

    @Test
    @DisplayName("无敌实体：致命子弹落在伤害闸门上，掉血为零、本体留在世界中")
    void invulnerableEntityTakesNoBulletDamage() {
        OcEngine engine = OcEngineTestSupport.engine(40L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        // The gunner rig that kills a normal ten health body in one hit (bullet damage 3,
        // shot on tick 5, contact on tick 8, hit settling on tick 9); the victim's type is
        // invulnerable.
        gunner(engine, 10L, 10L);
        OcEngineEntity victimType = OcEngineTestSupport.entity("victim");
        victimType.setInvulnerable(true);
        OcEngineEntityInstance victim = OcEngineInstances.spawn(engine, victimType, dimension,
                13L, 10L);

        for (int i = 0; i < 9; i++) {
            engine.tick();
        }
        assertEquals(0, OcEngineTestSupport.bulletCount(engine),
                "the shell was consumed: the no-damage came from the gate, not a missed shot");
        OcEngineTestSupport.assertAmount(10L, victim.getHealth(),
                "an invulnerable body loses no health to a lethal bullet");
        assertNotNull(victim.getChunk(), "the invulnerable body stays in the world");
    }

    @Test
    @DisplayName("无敌建筑：直击炮弹落在伤害闸门上，血量不变、仍站在锚定瓦上")
    void invulnerableBuildingTakesNoBulletDamage() {
        OcEngine engine = OcEngineTestSupport.engine(41L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        // The ally rig's shell flight: the shot is armed on an explicit target so the shell
        // flies east and contacts the 1x1 tower blocking the path (tick 9), settling on the tower
        // (tick 10), like the absolute ally test — except the tower is invulnerable.
        OcEngineEntity shooterType = OcEngineTestSupport.entity("raider");
        shooterType.setTeam(OcEngineTeams.ENEMY);
        shooterType.getTurrets().add(OcEngineTestSupport.turret(
                OcEngineTestSupport.bullet(3L, 20L, 1d, 4L), 5));
        OcEngineEntityInstance shooter = OcEngineInstances.spawn(engine, shooterType, dimension,
                10L, 10L);
        OcEngineEntity spotterType = OcEngineTestSupport.entity("spotter");
        spotterType.setTeam(OcEngineTeams.ALLY);
        OcEngineEntityInstance spotter = OcEngineInstances.spawn(engine, spotterType, dimension,
                16L, 10L);
        OcEngineBuilding towerType = OcEngineTestSupport.building("tower", 1, 1);
        towerType.setInvulnerable(true);
        OcEngineBuildingInstance tower = OcEngineInstances.instantiate(engine, towerType);
        tower.setLocation(new OcEngineLocation(dimension, 14L, 10L));
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        chunk.placeBuilding(tower);
        shooter.getTurrets().get(0).setTarget(spotter);

        for (int i = 0; i < SPLASH_HIT_TICKS; i++) {
            engine.tick();
        }
        // Tick 10: the first shell settles on the invulnerable tower; the cooldown fired a second
        // shell at the muzzle, so the single remaining bullet is that fresh shot.
        assertEquals(1, OcEngineTestSupport.bulletCount(engine), "the first shell settled on the tower");
        var fresh = OcEngineChunkAccess.bulletsIn(chunk).get(0);
        assertEquals(10.5d, fresh.getX(), 1e-9, "the remaining bullet is the second shot at the muzzle");
        assertEquals(10.5d, fresh.getY(), 1e-9);
        OcEngineTestSupport.assertAmount(50L, tower.getHealth(),
                "an invulnerable building loses no health to a direct hit");
        assertNotNull(tower.getChunk(), "the invulnerable building stays in the world");
        assertTrue(chunk.getTileInstance(14, 10).getBuilding().isPresent(),
                "the building still stands on its anchor tile");
    }

    @Test
    @DisplayName("instant kill：实体/建筑按战斗死亡路径移出世界；无敌单位照样被杀、护盾同时归零")
    void killRemovesBodiesFromTheWorldAndIgnoresInvulnerability() {
        OcEngine engine = OcEngineTestSupport.engine(42L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance doomed = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("doomed"), dimension, 5L, 5L);
        OcEngineBuildingInstance tower = OcEngineInstances.instantiate(engine,
                OcEngineTestSupport.building("tower", 1, 1));
        tower.setLocation(new OcEngineLocation(dimension, 13L, 10L));
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        chunk.placeBuilding(tower);

        OcEngineCombatSystem.kill(doomed);
        assertNull(doomed.getChunk(), "the killed entity left its chunk");
        OcEngineCombatSystem.kill(tower);
        assertNull(tower.getChunk(), "the killed building is off its chunk");
        assertTrue(chunk.getTileInstance(13, 10).getBuilding().isEmpty(),
                "the killed building was lifted off its anchor TileInstance");

        // The creative kill rides past the invulnerability flag: the invulnerable ghost (with a
        // shield) and the invulnerable keep die through the same removal path.
        OcEngineEntity ghostType = OcEngineTestSupport.entity("ghost");
        ghostType.setInvulnerable(true);
        ghostType.setMaxShield(OcEngineAmounts.natural(3L));
        OcEngineEntityInstance ghost = OcEngineInstances.spawn(engine, ghostType, dimension,
                6L, 6L);
        OcEngineBuilding keep = OcEngineTestSupport.building("keep", 2, 2);
        keep.setInvulnerable(true);
        OcEngineBuildingInstance keepBody = OcEngineInstances.instantiate(engine, keep);
        keepBody.setLocation(new OcEngineLocation(dimension, 10L, 8L));
        chunk.placeBuilding(keepBody);

        OcEngineCombatSystem.kill(ghost);
        assertNull(ghost.getChunk(), "the kill ignores invulnerability");
        OcEngineTestSupport.assertAmount(0L, ghost.getShield(),
                "the kill drove the shield to zero through the same arithmetic");
        OcEngineCombatSystem.kill(keepBody);
        assertNull(keepBody.getChunk(), "the invulnerable keep died too");
        assertTrue(chunk.getTileInstance(10, 8).getBuilding().isEmpty(),
                "the invulnerable keep was lifted off its anchor tile");
    }

    @Test
    @DisplayName("追踪弹：目标离开射击线后子弹逐 tick 转向并命中")
    void bulletsHomeOnATargetThatLeavesTheFiringLine() {
        OcEngine engine = OcEngineTestSupport.engine(43L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        stampGrass(dimension, 16L, 16L);
        OcEngineEntity shooterType = OcEngineTestSupport.entity("gunner");
        shooterType.setTeam(OcEngineTeams.ENEMY);
        shooterType.getTurrets().add(OcEngineTestSupport.turret(
                OcEngineTestSupport.bullet(10L, 20L, 1d, 4L), 5));
        OcEngineInstances.spawn(engine, shooterType, dimension, 10L, 10L);
        OcEngineEntityInstance target = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("runner"), dimension, 13L, 10L);

        // Five ticks: the turret fires its first shot due east at the target standing on the
        // firing line. From then on the target runs north, 0.4 tile per tick: a straight shell
        // would sail on east and never touch it again.
        for (int i = 0; i < 5; i++) {
            engine.tick();
        }
        assertEquals(1, OcEngineTestSupport.bulletCount(engine), "one shell in flight");
        for (int i = 0; i < 8 && target.getChunk() != null; i++) {
            var location = target.getLocation();
            target.setLocation(new OcEnginePreciseLocation(dimension, location.getX(),
                    location.getY() + 0.4d));
            engine.tick();
        }

        assertNull(target.getChunk(), "the homing shell caught the target that left the line");
        OcEngineTestSupport.assertAmount(0L, target.getHealth());
        assertEquals(0, OcEngineTestSupport.bulletCount(engine),
                "the shell was consumed on contact");
    }

    @Test
    @DisplayName("追踪目标中途死亡：子弹立刻消失，不会沿直线飞出去打后面的敌人")
    void aShellWhoseTargetDiesMidFlightIsRemoved() {
        OcEngine engine = OcEngineTestSupport.engine(44L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntity shooterType = OcEngineTestSupport.entity("gunner");
        shooterType.setTeam(OcEngineTeams.ENEMY);
        shooterType.getTurrets().add(OcEngineTestSupport.turret(
                OcEngineTestSupport.bullet(10L, 20L, 1d, 4L), 5));
        OcEngineInstances.spawn(engine, shooterType, dimension, 10L, 10L);
        OcEngineEntityInstance first = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("first"), dimension, 13L, 10L);
        OcEngineEntityInstance second = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("second"), dimension, 15L, 10L);

        for (int i = 0; i < 5; i++) {
            engine.tick();
        }
        assertEquals(1, OcEngineTestSupport.bulletCount(engine), "one shell in flight");
        OcEngineCombatSystem.kill(first);
        engine.tick();

        assertNull(first.getChunk(), "the first target died before the shell arrived");
        assertEquals(0, OcEngineTestSupport.bulletCount(engine),
                "the shell vanished with its target instead of flying on");
        assertNotNull(second.getChunk(), "the enemy standing behind the dead target survives");
        OcEngineTestSupport.assertAmount(10L, second.getHealth(),
                "the vanished shell never reached the bystander");
    }

    @Test
    @DisplayName("追踪目标换到别的维度：子弹立刻消失，不会在原维度继续飞")
    void aShellWhoseTargetLeavesTheDimensionIsRemoved() {
        OcEngine engine = OcEngineTestSupport.engine(45L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineDimension moon = OcEngineTestSupport.secondDimension(engine);
        OcEngineEntity shooterType = OcEngineTestSupport.entity("gunner");
        shooterType.setTeam(OcEngineTeams.ENEMY);
        shooterType.getTurrets().add(OcEngineTestSupport.turret(
                OcEngineTestSupport.bullet(10L, 20L, 1d, 4L), 5));
        OcEngineInstances.spawn(engine, shooterType, dimension, 10L, 10L);
        OcEngineEntityInstance target = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("traveller"), dimension, 13L, 10L);

        for (int i = 0; i < 5; i++) {
            engine.tick();
        }
        assertEquals(1, OcEngineTestSupport.bulletCount(engine), "one shell in flight");
        // The target takes a portal to the other dimension while the shell is still in flight.
        target.setLocation(new OcEnginePreciseLocation(moon, target.getLocation().getX(),
                target.getLocation().getY()));
        engine.tick();

        assertEquals(0, OcEngineTestSupport.bulletCount(engine),
                "the shell dropped when its target left the dimension");
        assertNotNull(target.getChunk(), "the target lives on in the other dimension");
        assertEquals(moon, target.getLocation().getDimension(),
                "the target is now in the second dimension");
        OcEngineTestSupport.assertAmount(10L, target.getHealth(),
                "the dropped shell never reached the target");
    }

    @Test
    @DisplayName("贴脸开火：第一步停在接触点发接触帧，下一 tick 才结算命中")
    void aPointBlankShellReportsItsContactFrameBeforeItLands() {
        OcEngine engine = OcEngineTestSupport.engine(46L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntity shooterType = OcEngineTestSupport.entity("gunner");
        shooterType.setTeam(OcEngineTeams.ENEMY);
        shooterType.getTurrets().add(OcEngineTestSupport.turret(
                OcEngineTestSupport.bullet(10L, 20L, 1d, 4L), 5));
        OcEngineInstances.spawn(engine, shooterType, dimension, 10L, 10L);
        OcEngineEntityInstance target = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("point-blank"), dimension, 11L, 10L);

        for (int i = 0; i < 5; i++) {
            engine.tick();
        }
        assertEquals(1, OcEngineTestSupport.bulletCount(engine), "the point-blank shot fired");
        engine.tick();

        // First flight step: the shell stops on the target's contact edge and reports that
        // position as its contact frame; the hit settles on the next tick, so the client gets two
        // bullet frames (muzzle + contact) and never sees the shell inside the target.
        assertEquals(1, OcEngineTestSupport.bulletCount(engine),
                "the shell reports its contact frame and waits for settlement");
        var contact = OcEngineChunkAccess.bulletsIn(dimension.loadChunk(0L, 0L)).get(0);
        assertEquals(10.95d, contact.getX(), 1e-6,
                "the contact frame sits on the target's 0.3 + 0.25 edge, 0.55 from its centre");
        assertEquals(10.5d, contact.getY(), 1e-6);
        assertNotNull(target.getChunk(), "the target is still alive on the contact frame");
        OcEngineTestSupport.assertAmount(10L, target.getHealth());

        engine.tick();
        assertEquals(0, OcEngineTestSupport.bulletCount(engine), "the contact settles on tick 7");
        assertNull(target.getChunk(), "the point-blank target died on the second step");
        OcEngineTestSupport.assertAmount(0L, target.getHealth());
    }

    @Test
    @DisplayName("子弹碰撞半径：实体接触按 目标 radius + 子弹 size 判定")
    void bulletSizeExtendsEntityContact() {
        OcEngine engine = OcEngineTestSupport.engine(47L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntity shooterType = OcEngineTestSupport.entity("gunner");
        shooterType.setTeam(OcEngineTeams.ENEMY);
        var shell = OcEngineTestSupport.bullet(10L, 20L, 1d, 4L);
        shell.setSize(0.25d);
        shooterType.getTurrets().add(OcEngineTestSupport.turret(shell, 5));
        OcEngineInstances.spawn(engine, shooterType, dimension, 10L, 10L);
        OcEngineEntityInstance target = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("target"), dimension, 12L, 10L);
        // 2.4 tiles from the gunner centre: after two 1-tile steps the swept segment reaches the
        // target. The target radius 0.3 alone does not reach; radius 0.3 + size 0.25 does, and the
        // contact point is 0.55 short of the target centre instead of the 0.4 step end.
        target.setLocation(new OcEnginePreciseLocation(dimension, 12.9d, 10.5d));

        for (int i = 0; i < 5; i++) {
            engine.tick();
        }
        assertEquals(1, OcEngineTestSupport.bulletCount(engine), "the cannon fired");
        engine.tick(); // tick 6: 1.4 tiles short of the target
        assertEquals(1, OcEngineTestSupport.bulletCount(engine), "the shell is still flying");
        OcEngineTestSupport.assertAmount(10L, target.getHealth(), "not in reach after one step");

        engine.tick(); // tick 7: contact at 12.35, inside 0.3 + 0.25; contact frame
        assertEquals(1, OcEngineTestSupport.bulletCount(engine),
                "the shell stops at the contact point and waits for settlement");
        var contact = OcEngineChunkAccess.bulletsIn(dimension.loadChunk(0L, 0L)).get(0);
        assertEquals(12.35d, contact.getX(), 1e-6,
                "the reported position is the first contact point, not the target centre");
        assertEquals(10.5d, contact.getY(), 1e-6);
        assertNotNull(target.getChunk(), "the target is still alive on the contact frame");
        OcEngineTestSupport.assertAmount(10L, target.getHealth(), "no damage before settlement");

        engine.tick(); // tick 8: the contact settles
        assertEquals(0, OcEngineTestSupport.bulletCount(engine),
                "the shell's collision radius reached the target and the hit settled");
        assertNull(target.getChunk(), "the target died from the extended contact");
        OcEngineTestSupport.assertAmount(0L, target.getHealth());
    }

    @Test
    @DisplayName("子弹碰撞半径：建筑占地按子弹 size 外扩（贴边飞过也算命中）")
    void bulletSizeGrowsTheBuildingFootprint() {
        OcEngine engine = OcEngineTestSupport.engine(48L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineBuildingInstance tower = OcEngineInstances.instantiate(engine,
                OcEngineTestSupport.building("tower", 1, 1));
        tower.setLocation(new OcEngineLocation(dimension, 14L, 10L));
        OcEngineChunk chunk = dimension.loadChunk(0L, 0L);
        chunk.placeBuilding(tower);
        var shell = OcEngineTestSupport.bullet(10L, 20L, 1d, 4L);
        shell.setSize(0.25d);
        var bullet = new OcEngineBulletInstance("i900048", shell);
        bullet.setX(10.5);
        bullet.setY(11.2); // 0.2 tile below the footprint: only the shell's radius reaches it
        bullet.setRotation(0d);
        OcEngineChunkAccess.addBullet(chunk, bullet);

        for (int i = 0; i < 4; i++) {
            engine.tick();
        }
        assertEquals(1, OcEngineTestSupport.bulletCount(engine),
                "the shell stops on the grown footprint edge and waits for settlement");
        var contact = OcEngineChunkAccess.bulletsIn(chunk).get(0);
        assertEquals(13.85d, contact.getX(), 1e-6,
                "the contact point is where the 0.25 radius meets the footprint at y=11.2");
        assertEquals(11.2d, contact.getY(), 1e-6);
        OcEngineTestSupport.assertAmount(50L, tower.getHealth(), "no damage before settlement");

        engine.tick();
        assertEquals(0, OcEngineTestSupport.bulletCount(engine),
                "the graze settled and the shell was consumed");
        OcEngineTestSupport.assertAmount(40L, tower.getHealth(), "the graze dealt direct damage");
    }

    @Test
    @DisplayName("子弹碰撞半径：反导弹电池射程按 电池 range + 子弹 size 判定")
    void bulletSizeExtendsTheAntiBulletRange() {
        OcEngine engine = OcEngineTestSupport.engine(49L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntity defType = OcEngineTestSupport.entity("defended");
        defType.getAntiBullet().add(OcEngineTestSupport.antiBullet(5d, 10L));
        OcEngineEntityInstance defender = OcEngineInstances.spawn(engine, defType,
                dimension, 10L, 5L);
        var shell = OcEngineTestSupport.bullet(10L, 20L, 0d, 4L);
        shell.setSize(0.25d);
        var bullet = new OcEngineBulletInstance("i900049", shell);
        bullet.setX(5.3); // 5.2 tiles from the battery centre: inside 5 + 0.25, outside 5
        bullet.setY(5.5);
        OcEngineChunkAccess.addBullet(dimension.loadChunk(0L, 0L), bullet);

        engine.tick();
        assertEquals(0, OcEngineTestSupport.bulletCount(engine),
                "the battery reached the shell's body at 5.2 tiles");
        OcEngineTestSupport.assertAmount(6L, defender.getAntiBullet().get(0).getCurrentPower(),
                "the interception spent the shell's power cost");
        OcEngineTestSupport.assertAmount(10L, defender.getHealth(), "the defender took no hit");
    }

    @Test
    @DisplayName("接触帧不被反导拦截：已经碰到目标的炮弹下一 tick 正常结算，电池不扣电")
    void aContactingShellIsNotInterceptedBeforeItSettles() {
        OcEngine engine = OcEngineTestSupport.engine(50L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntity shooterType = OcEngineTestSupport.entity("gunner");
        shooterType.setTeam(OcEngineTeams.ENEMY);
        shooterType.getTurrets().add(OcEngineTestSupport.turret(
                OcEngineTestSupport.bullet(3L, 20L, 1d, 4L), 5));
        OcEngineInstances.spawn(engine, shooterType, dimension, 10L, 10L);
        OcEngineEntity defType = OcEngineTestSupport.entity("defended");
        defType.getAntiBullet().add(OcEngineTestSupport.antiBullet(0.7d, 10L));
        OcEngineEntityInstance defender = OcEngineInstances.spawn(engine, defType,
                dimension, 13L, 10L);
        OcEngineAntiBulletInstance battery = defender.getAntiBullet().get(0);

        // Tick 5: shot; tick 7: the shell stands at 12.5, 1.0 from the defender's centre — outside
        // the battery's 0.7 + 0.25 reach; tick 8: it touches at 12.95 (0.55 away) and reports the
        // contact frame; tick 9: the hit settles even though the shell is now inside the battery's
        // reach — a battery must not take a shell that already landed.
        for (int i = 0; i < 7; i++) {
            engine.tick();
        }
        assertEquals(1, OcEngineTestSupport.bulletCount(engine), "the shell is still flying");
        OcEngineTestSupport.assertAmount(10L, defender.getHealth(), "not hit yet");
        OcEngineTestSupport.assertAmount(10L, battery.getCurrentPower(),
                "the battery has not spent power yet");

        engine.tick(); // tick 8: contact frame
        assertEquals(1, OcEngineTestSupport.bulletCount(engine),
                "the contacting shell reports its contact frame");
        OcEngineTestSupport.assertAmount(10L, defender.getHealth(),
                "no damage before the contact settles");
        OcEngineTestSupport.assertAmount(10L, battery.getCurrentPower(),
                "the battery did not steal the contacting shell");

        engine.tick(); // tick 9: the contact settles
        assertEquals(0, OcEngineTestSupport.bulletCount(engine),
                "the settled shell vanished");
        OcEngineTestSupport.assertAmount(7L, defender.getHealth(), "the 3 damage landed");
        OcEngineTestSupport.assertAmount(10L, battery.getCurrentPower(),
                "the battery spent nothing on the landed shell");
    }
}
