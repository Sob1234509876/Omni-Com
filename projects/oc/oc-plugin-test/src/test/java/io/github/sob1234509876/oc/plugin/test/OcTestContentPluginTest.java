package io.github.sob1234509876.oc.plugin.test;

import io.github.sob1234509876.oc.engine.OcEngine;
import lombok.NonNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

// The blank template's smoke tests: the plugin answers its name and survives a
// registration round against a fresh engine.
class OcTestContentPluginTest {

    @Test
    @DisplayName("插件名固定为 test-content")
    void nameIsStable() {
        var plugin = new OcTestContentPlugin();
        assertEquals("test-content", plugin.getName());
    }

    @Test
    @DisplayName("空白模板的注册是空操作，不惊动引擎")
    void registrationIsANoOp(@NonNull org.junit.jupiter.api.TestInfo info) {
        var plugin = new OcTestContentPlugin();
        var engine = new OcEngine(42L);
        engine.init();
        assertDoesNotThrow(() -> plugin.onRegister(engine));
    }
}
