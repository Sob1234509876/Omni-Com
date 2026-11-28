package io.github.sob1234509876.oc.server.api.instruction;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.annotation.Id;

import java.util.List;

/**
 * A standing transfer instruction the engine evaluates between two
 * inventories. {@code name} is the engine instruction name and doubles as the
 * storage id; {@code mode} selects how matching items are moved.
 */
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcApiInstruction {

    public static final String NAME_FIELD = "name";
    public static final String MODE_FIELD = "mode";
    public static final String SOURCE_INVENTORY_ID_FIELD = "sourceInventoryId";
    public static final String TARGET_INVENTORY_ID_FIELD = "targetInventoryId";
    public static final String ITEM_WHITE_LIST_FIELD = "itemWhiteList";
    public static final String ITEM_BLACK_LIST_FIELD = "itemBlackList";
    public static final String AMOUNT_FIELD = "amount";

    @Id
    private String name;
    @NonNull
    private String mode;
    private long sourceInventoryId;
    private long targetInventoryId;
    @NonNull
    private List<String> itemWhiteList;
    @NonNull
    private List<String> itemBlackList;
    @NonNull
    private String amount;

}
