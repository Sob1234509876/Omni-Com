package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import lombok.NonNull;

// The arsenal's assembly line: the factory component that trains units — the recipe user
// contract that makes the arsenal offer every TRAIN recipe (player, engineer, soldier, tank
// and base truck). A shared component definition, not a registry entry of its own. The
// warehouse is pure storage and carries no factory at all.
public final class OcTestArsenalAssembler {

    public static final String KEY = "oc.testplugin.factory.arsenal-assembler";

    private OcTestArsenalAssembler() {
    }

    // Creates the arsenal assembler component.
    public static OcEngineFactory create(@NonNull OcTestTypeContext context) {
        var assembler = new OcEngineFactory(KEY,
                "oc.testplugin.factory.arsenal-assembler.description", 0L);
        assembler.setBatchSize(OcEngineAmounts.ONE);
        // 同上：工厂 ÷3 走 tickStride=3（每 3 tick 推进 1 批），倍率调用点保持 ONE。
        assembler.setSpeedMultiplier(OcEngineAmounts.ONE);
        assembler.setTickStride(3);
        return context.put(OcTestArsenalAssembler.class, assembler);
    }
}
