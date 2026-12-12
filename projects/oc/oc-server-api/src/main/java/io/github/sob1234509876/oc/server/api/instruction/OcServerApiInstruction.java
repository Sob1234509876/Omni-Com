package io.github.sob1234509876.oc.server.api.instruction;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.annotation.Id;

import java.util.List;

// A standing transfer instruction the engine evaluates between two inventories. name is the
// engine instruction name and doubles as the storage id; mode selects how matching items are
// moved; loops and intervalTicks carry the lifecycle (completed rounds before self-unregistration,
// 0 = unlimited) and the dispatch rate limit (minimum tick distance, 0 = unthrottled). amount is
// a parseable non-negative decimal integer string (quantities may exceed long).
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerApiInstruction {

    public static final String NAME_FIELD = "name";
    public static final String MODE_FIELD = "mode";
    public static final String SOURCE_INVENTORY_ID_FIELD = "sourceInventoryId";
    public static final String TARGET_INVENTORY_ID_FIELD = "targetInventoryId";
    public static final String ITEM_WHITE_LIST_FIELD = "itemWhiteList";
    public static final String ITEM_BLACK_LIST_FIELD = "itemBlackList";
    public static final String AMOUNT_FIELD = "amount";
    public static final String LOOPS_FIELD = "loops";
    public static final String INTERVAL_TICKS_FIELD = "intervalTicks";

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
    // Completed rounds before the instruction unregisters itself; 0 = unlimited.
    private int loops;
    // Minimum tick distance between two actual dispatches; 0 = no rate limit.
    private long intervalTicks;

}
