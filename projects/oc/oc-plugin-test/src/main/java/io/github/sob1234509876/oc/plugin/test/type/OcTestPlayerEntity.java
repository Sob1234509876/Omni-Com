package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineTextures;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineAction;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventory;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineBuilder;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineTurret;
import io.github.sob1234509876.oc.plugin.test.OcPlayerFactionTeam;
import lombok.NonNull;

// The player: the engine's built-in body enriched into the classic engineer-fighter —
// the plugin adds the draft art, the faction, one cargo bag, one construction arm (the
// build path), one weapon (the sidearm, so ATTACK on a hostile lands damage) and one
// skill (the recycle action, which the ACTION order path runs). The movement numbers
// (speed, radius, health) stay the built-in's.
public final class OcTestPlayerEntity {

    // The engine's built-in key: the plugin enriches the registry entry in place.
    public static final String KEY = OcEngine.PLAYER_ENTITY_KEY;

    // The texture asset name (the readable short form the draft SVG is filed under).
    public static final String NAME = OcEngine.PLAYER_ENTITY_NAME;

    // The recycle action's registry key; the action is a player skill, not a registry
    // entry of its own.
    public static final String RECYCLE_ACTION_KEY = "oc.testplugin.action.recycle";

    private OcTestPlayerEntity() {
    }

    // Enriches the engine's built-in player entry; the entry stays the registry's own
    // object and nothing is put for it here.
    public static OcEngineEntity create(@NonNull OcTestTypeContext context) {
        var player = (OcEngineEntity) context.getEngine().registryOf(OcEngineApiEntity.class)
                .get(KEY);
        player.setTeam(context.get(OcPlayerFactionTeam.class, OcPlayerFactionTeam.class));
        player.setTexture(OcTestTypeResources.texture("entities", NAME));
        // 创造模式玩家（引擎内置的另一个类型）：同样挂上本插件的单位贴图，构造/创造
        // 模式切换后不再回退到单色占位；蓝图与行为不动。
        var creative = (OcEngineEntity) context.getEngine().registryOf(OcEngineApiEntity.class)
                .get(OcEngine.CREATIVE_PLAYER_ENTITY_KEY);
        if (creative != null) {
            creative.setTexture(OcTestTypeResources.texture("entities", "creative-player"));
        }
        // #8 全体降速 1/3：玩家本体 1 → 1/3 瓦/tick，转向 1 → 1/3 圈/tick。
        player.setMaxSpeed(1d / 3d);
        player.setRotationSpeed(1d / 3d);
        // 载员占位：玩家人形单位按 5 计（与士兵同；车斗 100 → 最多 20 个）。
        player.setCrewSize(OcEngineAmounts.natural(5L));
        // 加速度/减速度保持 1 不缩放，判断如下：期望速度 desired = min(maxSpeed, √(2·decel·dist))
        // 恒 ≤ maxSpeed，步长又夹到剩余距离，收敛性与 decel 的取值无关、不会发散；而 accel 与
        // decel 都 ≥ 任何类型的 maxSpeed（最大 4/9）， ramps 在一 tick 内饱和——与降速前
        // maxSpeed ≤ 1 时「一 tick 到全速」的形态完全一致。若同比缩到 1/3，行为逐 tick 相同
        // （仍一 tick 饱和），所以无需改动，保留默认值。
        var playerBag = new OcEngineInventory("oc.testplugin.inventory.player-bag",
                "oc.testplugin.inventory.player-bag.description", 0L);
        playerBag.setInputBus(true);
        playerBag.setOutputBus(true);
        playerBag.setSize(OcEngineAmounts.natural(1000L));
        player.getInventories().add(playerBag);
        player.getBuilders().add(context.get(OcTestPlayerBuilderArm.class, OcEngineBuilder.class));
        player.getTurrets().add(context.get(OcTestSidearmTurret.class, OcEngineTurret.class));
        var recycle = new OcEngineAction(RECYCLE_ACTION_KEY,
                "oc.testplugin.action.recycle.description", 0L, context.getRecycleLogic());
        player.getActions().add(recycle);
        return context.put(OcTestPlayerEntity.class, player);
    }
}
