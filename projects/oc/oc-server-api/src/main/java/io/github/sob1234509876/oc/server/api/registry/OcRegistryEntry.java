package io.github.sob1234509876.oc.server.api.registry;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;

// One GET /public/oc/registry entry: the registry value's identity projection (name, description,
// creationTime) plus the optional texture/icon links. textureUrl rides on entity and building
// entries, iconUrl on item entries; both are relative /public/oc/texture paths the client
// resolves against its request layer base url, and both are absent when the content type carries
// no texture/icon of its own (the client falls back to its vector rendering then).
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcRegistryEntry {

    public static final String NAME_FIELD = "name";
    public static final String DESCRIPTION_FIELD = "description";
    public static final String CREATION_TIME_FIELD = "creationTime";
    public static final String TEXTURE_URL_FIELD = "textureUrl";
    public static final String ICON_URL_FIELD = "iconUrl";

    @NonNull
    private String name;

    @NonNull
    private String description;

    private long creationTime;

    @Nullable
    private String textureUrl;

    @Nullable
    private String iconUrl;

}
