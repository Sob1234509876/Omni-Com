package io.github.sob1234509876.oc.server.api.registry;

import lombok.Data;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

// One recipe input row on a registry recipe entry: the item's registry key plus the exact
// decimal amount string (the same spelling the inventory commands carry). The client renders
// the recipe cost from it and pre-checks the builder's stock.
@Data
@RequiredArgsConstructor
public class OcRegistryInput {

    public static final String NAME_FIELD = "name";
    public static final String AMOUNT_FIELD = "amount";

    @NonNull
    private String name;

    @NonNull
    private String amount;

}
