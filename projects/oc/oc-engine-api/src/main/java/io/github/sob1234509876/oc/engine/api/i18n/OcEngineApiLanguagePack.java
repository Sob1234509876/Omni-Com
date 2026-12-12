package io.github.sob1234509876.oc.engine.api.i18n;

import lombok.NonNull;

import java.util.ResourceBundle;

// One language pack: a java.util.ResourceBundle keyed by the content lang keys
// ("oc.engine.entity.player" = "Player") plus the language code it answers for. The engine
// registers a built-in en-US pack at init(); plugins register their own packs (zh-CN and
// more) through the engine's i18n registry, overriding and extending the engine keys.
//
// The bundle travels as a standard ResourceBundle, so the physical properties files ride
// the shipping jar (lang/<base>_<locale>.properties) and load through the owner's own
// classloader — a pack is data, not engine state.
public interface OcEngineApiLanguagePack {

    // The language code this pack answers for (BCP 47 style, e.g. "zh-CN"/"en-US"). Doubles
    // as the registry key of the pack in the engine's i18n registry.
    @NonNull
    String getName();

    long getCreationTime();

    // The key → display text bundle of this pack. Iteration goes through getKeys(); lookups
    // through getString(key) fail loudly on unknown keys, so resolvers probe with
    // bundle.containsKey(key) (or via keySet on the merged projection) before reading.
    @NonNull
    ResourceBundle getBundle();

}
