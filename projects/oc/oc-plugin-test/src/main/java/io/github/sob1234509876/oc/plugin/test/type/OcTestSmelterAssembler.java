package io.github.sob1234509876.oc.plugin.test.type;

import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.gt.production.OcEngineFactory;
import lombok.NonNull;

// The smelter's assembly line: the factory component the smelting recipe hangs on — the
// smelter only smelts; unit assembly lives on the warehouse assembler. A shared component
// definition, not a registry entry of its own.
public final class OcTestSmelterAssembler {

    public static final String KEY = "oc.testplugin.factory.smelter-assembler";

    private OcTestSmelterAssembler() {
    }

    // Creates the smelter assembler component.
    public static OcEngineFactory create(@NonNull OcTestTypeContext context) {
        var smelterAssembler = new OcEngineFactory(KEY,
                "oc.testplugin.factory.smelter-assembler.description", 0L);
        smelterAssembler.setBatchSize(OcEngineAmounts.ONE);
        // 同上：工厂 ÷3 走 tickStride=3。
        smelterAssembler.setSpeedMultiplier(OcEngineAmounts.ONE);
        smelterAssembler.setTickStride(3);
        return context.put(OcTestSmelterAssembler.class, smelterAssembler);
    }
}
