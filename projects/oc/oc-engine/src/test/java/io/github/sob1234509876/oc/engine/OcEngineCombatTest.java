package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurretInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineAntiBulletInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineChunkAccess;
import io.github.sob1234509876.oc.engine.task.OcEngineAttackTask;
import io.github.sob1234509876.oc.googology.Natural;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Combat system: turret cooldown, bullet flight and hit application (shield first), anti bullet
 * interception and the explicit attack target. Bullet speed is one tile per tick in this suite, so
 * the flight math stays readable. One behaviour group per @Test.
 */
class OcEngineCombatTest {

    private static OcEngineEntityInstance gunner(OcEngine engine, long tileX, long tileY) {
        OcEngineEntity type = OcEngineTestSupport.entity("gunner");
        type.getTurrets().add(OcEngineTestSupport.turret(OcEngineTestSupport.bullet(3L, 20L, 1d, 4L), 5));
        return OcEngineInstances.spawn(engine, type, OcEngineTestSupport.dimension(engine), tileX, tileY);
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

        // The bullet hits the target at tick 8 (three tiles of flight at one tile per tick).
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
        victimType.setMaxShield(Natural.of(2L));
        victimType.setMaxHealth(Natural.of(10L));
        OcEngineEntityInstance victim = OcEngineInstances.spawn(engine, victimType, dimension, 13L, 10L);

        // Tick 5: shot; ticks 6-8: three tiles of flight; tick 8: hit.
        for (int i = 0; i < 8; i++) {
            engine.tick();
        }
        assertEquals(Natural.ZERO, victim.getShield(), "the shield absorbed the first two damage");
        assertEquals(Natural.of(9L), victim.getHealth(), "the rest went into health");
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
                (OcEngineAntiBulletInstance) defender.getAntiBullet().get(0);

        // Tick 5: shot; tick 6: one tile of flight, then the battery intercepts within its range.
        for (int i = 0; i < 6; i++) {
            engine.tick();
        }
        assertEquals(0, OcEngineTestSupport.bulletCount(engine), "the shell was intercepted");
        assertEquals(Natural.of(6L), battery.getCurrentPower(), "power 10 - 4 needed to destroy");
        assertEquals(Natural.of(10L), defender.getHealth(), "the defender took no damage");
    }

    @Test
    @DisplayName("攻击任务指定目标：任务把 target 写到炮塔实例上并优先攻击")
    void attackTaskPointsTheTurretAtAnExplicitTarget() {
        OcEngine engine = OcEngineTestSupport.engine(4L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance attacker = gunner(engine, 10L, 10L);
        // Off the flight line so the shell towards the explicit target cannot graze it.
        OcEngineEntityInstance bystander = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("bystander"), dimension, 12L, 12L);
        OcEngineEntityInstance farVictim = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("far"), dimension, 14L, 10L);
        OcEngineTurretInstance turret = (OcEngineTurretInstance) attacker.getTurrets().get(0);
        engine.submit(new OcEngineAttackTask("test", 0L, turret, farVictim));
        assertTrue(turret.getTarget().isEmpty(), "the task waits for the tick");
        engine.tick();
        assertSame(farVictim, turret.getTarget().orElse(null),
                "the attack task armed the turret's explicit target");

        for (int i = 0; i < 8; i++) {
            engine.tick();
        }
        assertEquals(Natural.of(10L), bystander.getHealth(),
                "the explicit target wins over the nearest acquisition");
        assertEquals(Natural.of(7L), farVictim.getHealth(),
                "one shell of 3 damage reached the far target");
    }

    @Test
    @DisplayName("超出派生射程（lifespan * speed）的目标不会被索敌开火")
    void outOfRangeTargetsAreIgnored() {
        OcEngine engine = OcEngineTestSupport.engine(5L);
        OcEngineDimension dimension = OcEngineTestSupport.dimension(engine);
        OcEngineEntityInstance attacker = gunner(engine, 10L, 10L);
        OcEngineEntityInstance far = OcEngineInstances.spawn(engine,
                OcEngineTestSupport.entity("distant"), dimension, 12L, 60L);
        engine.submit(new OcEngineAttackTask("test", 0L,
                (OcEngineTurretInstance) attacker.getTurrets().get(0), far));
        engine.tick();
        engine.tick();
        engine.tick();
        assertEquals(0, OcEngineTestSupport.bulletCount(engine), "out of range: nothing fired");
        assertEquals(Natural.of(10L), far.getHealth());
        assertNotNull(far.getChunk());
    }
}
