package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemStack;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;
import lombok.experimental.UtilityClass;

// The engine's inventory mutation helpers. Every take/put goes through here so three invariants
// hold no matter which system moves items: amounts never go negative (subtractClamped), the
// observable items list carries every change for the server push, and usedSpace always equals the
// sum of the stack amounts. Matching is by item name, so two independently built item types of
// the same name are the same good for the engine.
@UtilityClass
public class OcEngineInventoryAccess {

    // The total amount of the named item the inventory currently holds.
    @NonNull
    public OcGggIntegerNumber amountOf(@NonNull OcEngineApiInventoryInstance inventory,
            @NonNull String itemName) {
        OcGggIntegerNumber total = OcEngineAmounts.ZERO;
        for (OcEngineApiItemStack stack : inventory.getItems()) {
            if (stack.getType().getNameKey().equals(itemName)) {
                total = OcEngineAmounts.add(total, stack.getAmount());
            }
        }
        return total;
    }

    // Whether the inventory holds at least amount of the named item.
    public boolean hasAtLeast(@NonNull OcEngineApiInventoryInstance inventory,
            @NonNull String itemName, @NonNull OcGggIntegerNumber amount) {
        return OcEngineAmounts.atLeast(amountOf(inventory, itemName), amount);
    }

    // Storage the inventory can still accept; a beyond scale type size counts as unbounded and
    // saturates at BEYOND.
    @NonNull
    public OcGggIntegerNumber freeSpace(@NonNull OcEngineApiInventoryInstance inventory) {
        OcGggIntegerNumber size = inventory.getType().getSize();
        if (size.asBigIntegerNumber().isEmpty()) {
            return OcEngineAmounts.BEYOND;
        }
        return OcEngineAmounts.subtractClamped(size, inventory.getUsedSpace());
    }

    // Removes up to requested of the named item and returns the amount actually removed. Emptied
    // stacks leave the observable list; partial stacks keep their position.
    @NonNull
    public OcGggIntegerNumber take(@NonNull OcEngineApiInventoryInstance inventory,
            @NonNull String itemName, @NonNull OcGggIntegerNumber requested) {
        OcGggIntegerNumber remaining = OcEngineAmounts.natural(requested);
        OcGggIntegerNumber taken = OcEngineAmounts.ZERO;
        for (int i = inventory.getItems().size() - 1; i >= 0; i--) {
            if (remaining.isZero()) {
                break;
            }
            OcEngineApiItemStack stack = inventory.getItems().get(i);
            if (!stack.getType().getNameKey().equals(itemName)) {
                continue;
            }
            OcGggIntegerNumber available = OcEngineAmounts.natural(stack.getAmount());
            OcGggIntegerNumber move = OcEngineAmounts.min(available, remaining);
            stack.setAmount(OcEngineAmounts.subtractClamped(available, move));
            remaining = OcEngineAmounts.subtractClamped(remaining, move);
            taken = OcEngineAmounts.add(taken, move);
            if (stack.getAmount().isZero()) {
                inventory.getItems().remove(i);
            }
        }
        inventory.setUsedSpace(OcEngineAmounts.subtractClamped(inventory.getUsedSpace(), taken));
        return taken;
    }

    // Adds up to amount of the item, merged into an existing stack of the same item name or
    // appended as a new stack, and returns the amount actually stored — never more than the free
    // space, so inventory capacity is respected even when the caller overfills.
    @NonNull
    public OcGggIntegerNumber put(@NonNull OcEngineApiInventoryInstance inventory,
            @NonNull OcEngineItem item,
            @NonNull OcGggIntegerNumber amount) {
        OcGggIntegerNumber wanted = OcEngineAmounts.natural(amount);
        OcGggIntegerNumber free = freeSpace(inventory);
        OcGggIntegerNumber stored = OcEngineAmounts.min(wanted, free);
        if (stored.isZero()) {
            return OcEngineAmounts.ZERO;
        }
        for (OcEngineApiItemStack stack : inventory.getItems()) {
            if (stack.getType().getNameKey().equals(item.getNameKey())) {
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
