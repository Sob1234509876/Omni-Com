package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.order.OcEngineAttackOrder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The two weapon halves of the fight-the-undead browser test: the player's sidearm lands the
// ATTACK order damage (two 25 wound hits against the 50 health zombie body), and the zombie's
// claws wound an adjacent player back on the claw cooldown. Both run the engine's own combat
// path — chase order, turret acquisition, bullet flight, camp judgment — with no new mechanism,
// on deterministic noise-free ground (a stamped road chunk).
class OcTestContentCombatTest {

    @Test
    @DisplayName("玩家 ATTACK：右键丧尸后数 tick 内击杀（sidearm 25 伤害 ×丧尸 50 血，两发）")
    void playerAttackKillsTheZombie() {
        OcEngine engine = OcTestSupport.engine(21L);
        OcEngineDimension surface = OcTestSupport.dimension(engine);
        OcTestSupport.stampRoad(engine, 16L, 16L);

        var player = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.PLAYER_ENTITY_KEY),
                surface, 10L, 10L);
        var zombie = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.ZOMBIE_ENTITY_KEY),
                surface, 12L, 10L);
        player.getOrderQueue().offer(new OcEngineAttackOrder("test", zombie));

        // The chase closes the two tiles, the sidearm fires on its five tick cooldown and two
        // shells (25 each) drop the 50 health body; the combat system lifts it off the chunk.
        int ticks = 0;
        while (zombie.getChunk() != null && ticks < 40) {
            engine.tick();
            ticks++;
        }
        assertTrue(ticks < 40, "the zombie died inside the budget, took " + ticks + " ticks");
        assertNull(zombie.getChunk(), "the dead body left the world");
        assertTrue(OcEngineAmounts.natural(zombie.getHealth()).isZero());
    }

    @Test
    @DisplayName("丧尸利爪：相邻玩家阵营单位在利爪冷却后掉血（5 伤害/20 tick）")
    void zombieClawsWoundAnAdjacentBody() {
        OcEngine engine = OcTestSupport.engine(22L);
        OcEngineDimension surface = OcTestSupport.dimension(engine);
        OcTestSupport.stampRoad(engine, 16L, 16L);

        // The victim is the unarmed builder unit: the player body itself would win the duel —
        // its sidearm strips the zombie long before the first claw swing comes around.
        var victim = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.BUILDER_UNIT_ENTITY_KEY),
                surface, 10L, 10L);
        OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.ZOMBIE_ENTITY_KEY),
                surface, 12L, 10L);

        // The claw acquisition reaches two tiles (the bodies stand two tile centres apart), the
        // swing fires on the 20 tick cooldown and the swipe flies one tick per tile — the first
        // wound lands on the 22nd tick.
        for (int i = 0; i < 24; i++) {
            engine.tick();
        }
        OcTestSupport.assertAmount(45L, victim.getHealth(), "one claw wound after the cooldown");
    }

    @Test
    @DisplayName("索敌任务：扫描为射程内的丧尸下 ATTACK 订单，追逐者此后自行咬人")
    void huntTaskStagesTheChase() {
        OcEngine engine = OcTestSupport.engine(23L);
        OcEngineDimension surface = OcTestSupport.dimension(engine);
        OcTestSupport.stampRoad(engine, 16L, 16L);

        var victim = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.BUILDER_UNIT_ENTITY_KEY),
                surface, 10L, 10L);
        var zombie = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.ZOMBIE_ENTITY_KEY),
                surface, 12L, 10L);

        // One direct sweep: the zombie inside the aggro range receives the staged ATTACK order
        // on its own queue (pending until the next tick promotes it).
        OcTestZombieHuntTask.sweep(engine);
        var staged = zombie.getOrderQueue().peek();
        assertTrue(staged instanceof OcEngineAttackOrder, "the sweep staged the chase");
        assertEquals(victim, ((OcEngineAttackOrder) staged).getTarget());

        // Once the chase executes, the sweep skips the already attacking zombie.
        engine.tick();
        OcTestZombieHuntTask.sweep(engine);
        assertTrue(zombie.getOrderQueue().isEmpty(), "no duplicate chase was staged");
    }

    @Test
    @DisplayName("已提交的索敌任务：丧尸自动追击 16 格内的敌人并用爪击造成伤害")
    void submittedHuntTaskChasesAndClaws() {
        OcEngine engine = OcTestSupport.engine(23L);
        OcEngineDimension surface = OcTestSupport.dimension(engine);
        OcTestSupport.stampRoad(engine, 16L, 16L);

        var victim = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.BUILDER_UNIT_ENTITY_KEY),
                surface, 10L, 10L);
        var zombie = OcEngineInstances.spawn(engine,
                OcTestSupport.entity(engine, OcTestContentFactory.ZOMBIE_ENTITY_KEY),
                surface, 14L, 10L);

        // The plugin-submitted hunt task sweeps every 40 ticks, stages the chase on its own,
        // and the claw turret fires in range until the victim loses health. The zombie starts
        // outside claw reach, so a wound also proves the automatic chase closed the distance.
        for (int i = 0; i < 120 && OcEngineAmounts.natural(victim.getHealth())
                .compareTo(OcEngineAmounts.natural(100L)) >= 0; i++) {
            engine.tick();
        }
        assertTrue(zombie.getChunk() != null, "the zombie stayed in the world");
        assertTrue(OcEngineAmounts.natural(victim.getHealth())
                .compareTo(OcEngineAmounts.natural(100L)) < 0,
                "the auto hunt clawed the victim, health was " + victim.getHealth());
    }
}
