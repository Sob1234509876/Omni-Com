package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import lombok.NonNull;

// The warehouse's assembly line: the factory component that trains entities — the recipe
// user contract that makes the assembly line offer its TRAIN recipes. A shared component
// definition, not a registry entry of its own.
public final class OcTestWarehouseAssembler {

    public static final String KEY = "oc.testplugin.factory.warehouse-assembler";

    private OcTestWarehouseAssembler() {
    }

    // Creates the warehouse assembler component.
    public static OcEngineFactory create(@NonNull OcTestTypeContext context) {
        var assembler = new OcEngineFactory(KEY,
                "oc.testplugin.factory.warehouse-assembler.description", 0L);
        assembler.setBatchSize(OcEngineAmounts.ONE);
        // speedMultiplier 是整数数量，1/3 不可表达：用户要求的工厂 ÷3 改走 tickStride=3
        // （每 3 tick 推进 1 批，精确 ÷3），倍率调用点保持 ONE。
        assembler.setSpeedMultiplier(OcEngineAmounts.ONE);
        assembler.setTickStride(3);
        return context.put(OcTestWarehouseAssembler.class, assembler);
    }
}
