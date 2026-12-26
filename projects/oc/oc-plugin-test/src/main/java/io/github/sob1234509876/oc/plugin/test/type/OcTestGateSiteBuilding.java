package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineInstances;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.plugin.test.OcTestTileTag;
import lombok.NonNull;

// 玩家建造的地狱门：工地占位类型（tilesCanBeOn 与其他建筑同款 buildable）。portalSite/portalType
// 让 advanceBuild 的完工分支拆掉工地占位、改为 spawnPortal 放门（未配对 → 与最旧未配对门
// FIFO 配对）。OcEngineBuildRecipe 的 output 槽位需要一个 building 类型——工地占位就是那个
// 取舍：门本体是 portal 实例不是建筑，没有占位类型配方构造器无法成立。
// 足迹 2x2 = 门本体的占地（OcEngineInstances 的传送门足迹，锚点在左上角）：工地
// 必须把门将占据的四格全部预留住，否则邻格的建筑会让完工时的传送门落点检查
// 拒绝放门（门落点四格必须全空且可通行）。
public final class OcTestGateSiteBuilding {

    public static final String KEY = "oc.testplugin.building.gate-site";

    private OcTestGateSiteBuilding() {
    }

    // Creates the gate site placeholder type (registration stays with the factory).
    public static OcEngineBuilding create(@NonNull OcTestTypeContext context) {
        var gateSite = new OcEngineBuilding(KEY,
                "oc.testplugin.building.gate-site.description", 0L);
        gateSite.setWidth(OcEngineInstances.PORTAL_FOOTPRINT);
        gateSite.setHeight(OcEngineInstances.PORTAL_FOOTPRINT);
        gateSite.setMaxHealth(OcEngineAmounts.natural(200L));
        gateSite.getTilesCanBeOn().add(context.get(OcTestBuildableTileTag.class, OcTestTileTag.class));
        gateSite.setTexture(OcTestTypeResources.texture("projectiles", "gate-portal"));
        return context.put(OcTestGateSiteBuilding.class, gateSite);
    }
}
