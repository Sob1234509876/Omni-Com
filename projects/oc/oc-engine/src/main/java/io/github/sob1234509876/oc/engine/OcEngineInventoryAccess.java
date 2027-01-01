package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemStack;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;
import lombok.experimental.UtilityClass;

// The engine's inventory mutation helpers. Every take/put goes through here so two invariants
// hold no matter which system moves items: amounts never go negative (subtractClamped), and the
// stack amount's observable value fires for every quantity change (the observable items list
// itself fires only when a stack enters, leaves or is replaced). The inventory itself recomputes
// usedSpace from its stacks before its content change event fires, so usedSpace always equals the
// sum of the stack amounts even when a stack is changed directly through its observable amount.
// Matching is by item name, so two independently built item types of the same name are the same
// good for the engine.
@UtilityClass
public class OcEngineInventoryAccess {

    // The total amount of the named item the inventory currently holds.
    @NonNull
    public OcGggIntegerNumber amountOf(@NonNull OcEngineApiInventoryInstance inventory,
            @NonNull String itemName) {
        OcGggIntegerNumber total = OcEngineAmounts.ZERO;
        for (OcEngineApiItemStack stack : inventory.getItems()) {
            if (stack.getType().getNameKey().equals(itemName)) {
                total = OcEngineAmounts.add(total, stack.getAmount().get().orElseThrow());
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
            OcGggIntegerNumber available = OcEngineAmounts.natural(
                    stack.getAmount().get().orElseThrow());
            OcGggIntegerNumber move = OcEngineAmounts.min(available, remaining);
            remaining = OcEngineAmounts.subtractClamped(remaining, move);
            taken = OcEngineAmounts.add(taken, move);
            OcGggIntegerNumber left = OcEngineAmounts.subtractClamped(available, move);
            if (left.isZero()) {
                // Remove first: the list event closes the stack's inventory amount subscription
                // and announces the content change once; zeroing the detached stack still lets
                // its own amount listeners see the final zero without bumping the inventory again.
                inventory.getItems().remove(i);
                stack.getAmount().set(left);
            } else {
                stack.getAmount().set(left);
            }
        }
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
                stack.getAmount().set(OcEngineAmounts.add(stack.getAmount().get().orElseThrow(),
                        stored));
                return stored;
            }
        }
        OcEngineItemStack created = OcEngineItemStack.of(item, stored);
        inventory.getItems().add(created);
        return stored;
    }
}
