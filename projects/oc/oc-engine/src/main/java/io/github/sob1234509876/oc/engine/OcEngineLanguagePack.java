package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.i18n.OcEngineApiLanguagePack;
import lombok.Data;
import lombok.NonNull;

import java.util.ResourceBundle;

// Implementation of OcEngineApiLanguagePack: a language code plus the ResourceBundle carrying
// its key → display text pairs. Pure data — the bundle is loaded by whoever builds the pack
// (the engine from its own lang/engine bundle, a plugin from the lang files inside its jar),
// so this class never touches resource loading itself.
@Data
public class OcEngineLanguagePack implements OcEngineApiLanguagePack {

    // The language code ("zh-CN"/"en-US"); doubles as the pack's registry key.
    @NonNull
    private String name;

    private final long creationTime;

    @NonNull
    private ResourceBundle bundle;

}
