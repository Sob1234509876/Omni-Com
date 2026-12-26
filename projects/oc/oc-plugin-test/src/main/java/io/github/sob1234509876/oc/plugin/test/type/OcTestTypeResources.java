package io.github.sob1234509876.oc.plugin.test.type;

import lombok.NonNull;

import java.net.URL;

// The texture resolver the type definitions share. The approved draft SVGs ride the plugin
// jar under /textures/<kind>/<name>.svg; the URL only travels as data through the HasTexture
// and HasIcon fields — the consuming side decides later what it renders from them. The asset
// names stay the readable short form.
public final class OcTestTypeResources {

    private OcTestTypeResources() {
    }

    @NonNull
    public static URL texture(@NonNull String kind, @NonNull String name) {
        URL url = OcTestTypeResources.class.getResource(
                "/textures/" + kind + "/" + name + ".svg");
        if (url == null) {
            throw new IllegalStateException(
                    "texture resource missing: /textures/" + kind + "/" + name + ".svg");
        }
        return url;
    }
}
