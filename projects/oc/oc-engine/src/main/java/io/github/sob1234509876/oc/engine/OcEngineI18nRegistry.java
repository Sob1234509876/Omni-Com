package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.i18n.OcEngineApiLanguagePack;
import lombok.NonNull;

import java.util.Optional;
import java.util.Properties;
import java.util.Set;

// The language pack registry: a name keyed OcEngineApiRegistry of OcEngineApiLanguagePack
// entries (the name being the language code), living in the engine's registries under
// OcEngineApiLanguagePack.class like every other content kind. On top of the plain map
// surface it adds the i18n vocabulary the server speaks:
//
// - register(pack): puts the pack under its language code. Re-registering a code replaces
//   the earlier pack wholesale (later registration wins), which is how a plugin's en-US
//   pack takes over from the engine built-in one.
// - byLanguage(code): the pack registered under the code, empty when none.
// - languages(): every registered language code.
// - mergedBundle(code): the merged key → text projection of every registered pack whose
//   language matches, in registration order with later keys overriding earlier ones. With
//   one pack per code this is that pack's bundle; the merge keeps the projection honest if
//   several packs per language ever coexist (a source that put its pack under a custom key).
public class OcEngineI18nRegistry extends OcEngineRegistry<OcEngineApiLanguagePack> {

    // Registers the pack under its own language code.
    public void register(@NonNull OcEngineApiLanguagePack pack) {
        put(pack.getName(), pack);
    }

    // The pack registered under the language code; empty when no pack answers for it.
    @NonNull
    public Optional<OcEngineApiLanguagePack> byLanguage(@NonNull String language) {
        return Optional.ofNullable(get(language));
    }

    // Every registered language code, in registration order.
    @NonNull
    public Set<String> languages() {
        return keySet();
    }

    // The merged key → text projection of all packs answering for the language, registration
    // order, later keys overriding earlier. Properties (not Map) because the pack content is
    // exactly a properties shaped key set and the server serves it verbatim.
    @NonNull
    public Properties mergedBundle(@NonNull String language) {
        var merged = new Properties();
        for (OcEngineApiLanguagePack pack : values()) {
            if (pack.getName().equals(language)) {
                var bundle = pack.getBundle();
                for (var keys = bundle.getKeys(); keys.hasMoreElements(); ) {
                    var key = (String) keys.nextElement();
                    merged.setProperty(key, bundle.getString(key));
                }
            }
        }
        return merged;
    }

}
