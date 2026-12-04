package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntityTag;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineInventoryAccess;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineCarrierInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItemStack;
import io.github.sob1234509876.oc.engine.task.OcEngineLoadTask;
import io.github.sob1234509876.oc.engine.task.OcEngineTransferTask;
import io.github.sob1234509876.oc.engine.task.OcEngineUnloadTask;
import io.github.sob1234509876.oc.googology.Natural;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Phase 600: executes the movement-of-goods tasks — transfers between inventories, cargo loading and
 * unloading. Transfers respect both the source's stock and the target's free space, so an
 * overfilled request moves what actually fits; the task is marked done either way, which is the
 * signal the instruction system watches for its in-flight accounting.
 *
 * <p>Pipe instances are recharged in the regeneration phase (phase 800), like portals: the API pipe
 * exposes only its output side, so the engine defines no automatic pipe routing.
 */
public final class OcEngineLogisticSystem implements OcEngineSimulationSystem {

    @NonNull
    private final List<OcEngineTransferTask> transferQueue = new ArrayList<>();

    @NonNull
    private final List<OcEngineLoadTask> loadQueue = new ArrayList<>();

    @NonNull
    private final List<OcEngineUnloadTask> unloadQueue = new ArrayList<>();

    public void submit(@NonNull OcEngineTransferTask task) {
        transferQueue.add(task);
    }

    public void submit(@NonNull OcEngineLoadTask task) {
        loadQueue.add(task);
    }

    public void submit(@NonNull OcEngineUnloadTask task) {
        unloadQueue.add(task);
    }

    @Override
    public @NonNull String name() {
        return "logistic";
    }

    @Override
    public int order() {
        return 600;
    }

    @Override
    public void tick(@NonNull OcEngine engine) {
        for (OcEngineTransferTask task : List.copyOf(transferQueue)) {
            transfer(task);
        }
        transferQueue.clear();
        for (OcEngineLoadTask task : List.copyOf(loadQueue)) {
            load(task);
        }
        loadQueue.clear();
        for (OcEngineUnloadTask task : List.copyOf(unloadQueue)) {
            unload(engine, task);
        }
        unloadQueue.clear();
    }

    /** Moves up to the requested amount, bounded by source stock and target capacity. */
    private void transfer(@NonNull OcEngineTransferTask task) {
        OcEngineItemStack stack = task.getStack();
        String itemName = stack.getType().getName();
        Natural available = OcEngineInventoryAccess.amountOf(task.getSource(), itemName);
        Natural free = OcEngineInventoryAccess.freeSpace(task.getTarget());
        Natural amount = OcEngineAmounts.natural(stack.getAmount()).min(available).min(free);
        Natural taken = OcEngineInventoryAccess.take(task.getSource(), itemName, amount);
        OcEngineInventoryAccess.put(task.getTarget(), stack.getType(), taken);
        task.setDone(true);
    }

    /** Loads entities into the carrier while the tag filters and the capacity allow. */
    private void load(@NonNull OcEngineLoadTask task) {
        OcEngineCarrierInstance carrier = task.getCarrierInstance();
        for (OcEngineEntityInstance entity : task.getEntities()) {
            if (entity.getChunk() == null || carrier.getEntities().contains(entity)) {
                continue;
            }
            if (!tagsAllowed(entity, carrier.getType().getEntityWhiteList(),
                    carrier.getType().getEntityBlackList())) {
                continue;
            }
            Natural size = OcEngineAmounts.natural(entity.getType().getSize());
            Natural capacity = OcEngineAmounts.subtractClamped(carrier.getType().getMaxSize(),
                    carrier.getUsedSpace());
            if (OcEngineAmounts.lessThan(capacity, size)) {
                continue;
            }
            entity.getChunk().getEntities().remove(entity);
            entity.setChunk(null);
            carrier.getEntities().add(entity);
            carrier.setUsedSpace(OcEngineAmounts.add(carrier.getUsedSpace(), size));
        }
    }

    /** Places the listed entities back at the carrier owner's position. */
    private void unload(@NonNull OcEngine engine, @NonNull OcEngineUnloadTask task) {
        OcEngineCarrierInstance carrier = task.getCarrierInstance();
        OcEngineChunk ownerChunk = ownerChunk(carrier);
        for (OcEngineEntityInstance entity : task.getEntities()) {
            if (!carrier.getEntities().contains(entity)) {
                continue;
            }
            Natural size = OcEngineAmounts.natural(entity.getType().getSize());
            carrier.getEntities().remove(entity);
            carrier.setUsedSpace(OcEngineAmounts.subtractClamped(carrier.getUsedSpace(), size));
            if (ownerChunk == null) {
                continue;
            }
            OcEngineDimension dimension = OcEngineChunkAccess.dimensionOf(engine, ownerChunk);
            double[] position = ownerPosition(carrier);
            entity.setLocation(new io.github.sob1234509876.oc.engine.OcEnginePreciseLocation(
                    dimension, position[0], position[1]));
            ownerChunk.getEntities().add(entity);
            entity.setChunk(ownerChunk);
        }
    }

    /** Whether the entity's tags pass the white/black name filter (empty white list = all allowed). */
    static boolean tagsAllowed(@NonNull OcEngineEntityInstance entity,
            @NonNull Iterable<OcEngineApiEntityTag> whiteList,
            @NonNull Iterable<OcEngineApiEntityTag> blackList) {
        List<String> tagNames = new ArrayList<>();
        for (var tag : entity.getType().getTags()) {
            tagNames.add(tag.getName());
        }
        for (var black : blackList) {
            if (tagNames.contains(black.getName())) {
                return false;
            }
        }
        boolean whiteEmpty = !whiteList.iterator().hasNext();
        if (whiteEmpty) {
            return true;
        }
        for (var white : whiteList) {
            if (tagNames.contains(white.getName())) {
                return true;
            }
        }
        return false;
    }

    private OcEngineChunk ownerChunk(@NonNull OcEngineCarrierInstance carrier) {
        if (carrier.getOwner() instanceof OcEngineEntityInstance entity) {
            return entity.getChunk();
        }
        if (carrier.getOwner() instanceof OcEngineBuildingInstance building) {
            return building.getChunk();
        }
        return null;
    }

    @NonNull
    private double[] ownerPosition(@NonNull OcEngineCarrierInstance carrier) {
        if (carrier.getOwner() instanceof OcEngineEntityInstance entity) {
            return new double[]{entity.getLocation().getX(), entity.getLocation().getY()};
        }
        if (carrier.getOwner() instanceof OcEngineBuildingInstance building) {
            return new double[]{building.getLocation().getX() + 0.5d,
                    building.getLocation().getY() + 0.5d};
        }
        return new double[]{0.5d, 0.5d};
    }
}
