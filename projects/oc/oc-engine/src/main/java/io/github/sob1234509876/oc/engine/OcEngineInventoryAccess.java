package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemStack;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.NonNull;
import lombok.experimental.UtilityClass;

/**
 * The engine's inventory mutation helpers. Every take/put goes through here so three invariants hold
 * no matter which system moves items: amounts never go negative ({@link Natural#subtractClamped}),
 * the observable {@code items} list carries every change for the server push, and {@code usedSpace}
 * always equals the sum of the stack amounts. Matching is by item <em>name</em>, so two independently
 * built item types of the same name are the same good for the engine.
 */
@UtilityClass
public class OcEngineInventoryAccess {

    /** The total amount of the named item the inventory currently holds. */
    @NonNull
    public Natural amountOf(@NonNull OcEngineApiInventoryInstance inventory, @NonNull String itemName) {
        Natural total = Natural.ZERO;
        for (OcEngineApiItemStack stack : inventory.getItems()) {
            if (stack.getType().getName().equals(itemName)) {
                total = total.add(OcEngineAmounts.natural(stack.getAmount()));
            }
        }
        return total;
    }

    /** Whether the inventory holds at least {@code amount} of the named item. */
    public boolean hasAtLeast(@NonNull OcEngineApiInventoryInstance inventory, @NonNull String itemName,
            @NonNull NaturalNumber amount) {
        return OcEngineAmounts.atLeast(amountOf(inventory, itemName), amount);
    }

    /** Storage the inventory can still accept, saturated at {@link Natural#BEYOND} when unbounded. */
    @NonNull
    public Natural freeSpace(@NonNull OcEngineApiInventoryInstance inventory) {
        Natural size = OcEngineAmounts.natural(inventory.getType().getSize());
        if (size.isBeyond()) {
            return Natural.BEYOND;
        }
        return size.subtractClamped(OcEngineAmounts.natural(inventory.getUsedSpace()));
    }

    /**
     * Removes up to {@code requested} of the named item and returns the amount actually removed.
     * Emptied stacks leave the observable list; partial stacks keep their position.
     */
    @NonNull
    public Natural take(@NonNull OcEngineApiInventoryInstance inventory, @NonNull String itemName,
            @NonNull NaturalNumber requested) {
        Natural remaining = OcEngineAmounts.natural(requested);
        Natural taken = Natural.ZERO;
        for (int i = inventory.getItems().size() - 1; i >= 0; i--) {
            if (remaining.isZero()) {
                break;
            }
            OcEngineApiItemStack stack = inventory.getItems().get(i);
            if (!stack.getType().getName().equals(itemName)) {
                continue;
            }
            Natural available = OcEngineAmounts.natural(stack.getAmount());
            Natural move = available.min(remaining);
            stack.setAmount(available.subtractClamped(move));
            remaining = remaining.subtractClamped(move);
            taken = taken.add(move);
            if (stack.getAmount().isZero()) {
                inventory.getItems().remove(i);
            }
        }
        inventory.setUsedSpace(OcEngineAmounts.natural(inventory.getUsedSpace()).subtractClamped(taken));
        return taken;
    }

    /**
     * Adds up to {@code amount} of the item, merged into an existing stack of the same item name or
     * appended as a new stack, and returns the amount actually stored — never more than the free
     * space, so inventory capacity is respected even when the caller overfills.
     */
    @NonNull
    public Natural put(@NonNull OcEngineApiInventoryInstance inventory,
            @NonNull OcEngineItem item,
            @NonNull NaturalNumber amount) {
        Natural wanted = OcEngineAmounts.natural(amount);
        Natural free = freeSpace(inventory);
        Natural stored = wanted.min(free);
        if (stored.isZero()) {
            return Natural.ZERO;
        }
        for (OcEngineApiItemStack stack : inventory.getItems()) {
            if (stack.getType().getName().equals(item.getName())) {
                stack.setAmount(OcEngineAmounts.add(stack.getAmount(), stored));
                inventory.setUsedSpace(OcEngineAmounts.add(inventory.getUsedSpace(), stored));
                return stored;
            }
        }
        OcEngineItemStack created = OcEngineItemStack.of(item, stored);
        inventory.getItems().add(created);
        inventory.setUsedSpace(OcEngineAmounts.add(inventory.getUsedSpace(), stored));
        return stored;
    }
}
