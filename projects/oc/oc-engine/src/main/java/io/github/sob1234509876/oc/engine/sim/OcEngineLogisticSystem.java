package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineInventoryAccess;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityTag;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.task.OcEngineTransferTask;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.List;

// After order progress: executes the movement-of-goods transfer tasks (the internal mechanism the
// standing instruction system issues its replenishments with; entity cargo and location pickups
// are order queue concerns now, see OcEngineOrderProgressSystem). Transfers respect both the
// source's stock and the target's free space, so an overfilled request moves what actually fits;
// the task is marked done either way, which is the signal the instruction system watches for its
// in-flight accounting.
//
// Pipe instances are recharged by the regeneration system right after this phase, like portals:
// the API pipe exposes only its output side, so the engine defines no automatic pipe routing.
public final class OcEngineLogisticSystem implements OcEngineSimulationSystem {

    @NonNull
    private final List<OcEngineTransferTask> transferQueue = new ArrayList<>();

    public void submit(@NonNull OcEngineTransferTask task) {
        transferQueue.add(task);
    }

    @Override
    public @NonNull String name() {
        return "logistic";
    }

    @Override
    public void tick(@NonNull OcEngine engine) {
        for (OcEngineTransferTask task : List.copyOf(transferQueue)) {
            transfer(task);
        }
        transferQueue.clear();
    }

    // Moves up to the requested amount, bounded by source stock and target capacity.
    private void transfer(@NonNull OcEngineTransferTask task) {
        OcEngineItemStack stack = task.getStack();
        String itemName = stack.getType().getNameKey();
        OcGggIntegerNumber available = OcEngineInventoryAccess.amountOf(task.getSource(), itemName);
        OcGggIntegerNumber free = OcEngineInventoryAccess.freeSpace(task.getTarget());
        OcGggIntegerNumber amount = OcEngineAmounts.min(
                OcEngineAmounts.min(OcEngineAmounts.natural(stack.getAmount()), available), free);
        OcGggIntegerNumber taken = OcEngineInventoryAccess.take(task.getSource(), itemName, amount);
        OcEngineInventoryAccess.put(task.getTarget(), stack.getType(), taken);
        task.setDone(true);
    }

    // Whether the entity's tags pass the white/black name filter (empty white list = all allowed).
    static boolean tagsAllowed(@NonNull OcEngineEntityInstance entity,
            @NonNull Iterable<OcEngineApiEntityTag> whiteList,
            @NonNull Iterable<OcEngineApiEntityTag> blackList) {
        List<String> tagNames = new ArrayList<>();
        for (var tag : entity.getType().getTags()) {
            tagNames.add(tag.getNameKey());
        }
        for (var black : blackList) {
            if (tagNames.contains(black.getNameKey())) {
                return false;
            }
        }
        boolean whiteEmpty = !whiteList.iterator().hasNext();
        if (whiteEmpty) {
            return true;
        }
        for (var white : whiteList) {
            if (tagNames.contains(white.getNameKey())) {
                return true;
            }
        }
        return false;
    }
}
