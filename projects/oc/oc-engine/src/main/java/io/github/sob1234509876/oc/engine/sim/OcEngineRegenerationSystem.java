package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.List;

// After portal: passive recovery, all arithmetic saturating: entity and building health and
// shield regenerate up to their type maximums, anti bullet batteries recharge their power,
// portal instances refill their flow budget and pipe instances (attached to the inventories of
// loaded entities and buildings) refill theirs. Regeneration caps at the type maximum, so no
// amount can push a value past its ceiling.
public final class OcEngineRegenerationSystem implements OcEngineSimulationSystem {

    @Override
    public @NonNull String name() {
        return "regeneration";
    }

    @Override
    public void tick(@NonNull OcEngine engine) {
        for (OcEngineDimension dimension : engine.dimensions()) {
            regenerate(dimension);
            for (OcEngineChunk chunk : loadedChunks(dimension)) {
                for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    regenerate(entity);
                }
                for (OcEngineBuildingInstance building : OcEngineChunkAccess.buildingsIn(chunk)) {
                    regenerate(building);
                }
                for (var pipe : OcEngineChunkAccess.pipesIn(chunk)) {
                    pipe.setFlow(OcEngineAmounts.min(
                            OcEngineAmounts.add(pipe.getFlow(), pipe.getType().getFlowRegenerationRate()),
                            pipe.getType().getMaxFlow()));
                }
            }
        }
    }

    // A placed portal (a world object on the dimension, not a component of an entity or a
    // building) recharges exactly like a mounted one: it spent its flow on the entities it
    // sent and never used to get it back.
    private void regenerate(@NonNull OcEngineDimension dimension) {
        for (OcEnginePortalInstance placed : dimension.getPortals()) {
            placed.setFlow(OcEngineAmounts.min(
                    OcEngineAmounts.add(placed.getFlow(), placed.getType().getFlowRegenerationRate()),
                    placed.getType().getMaxFlow()));
        }
    }

    private void regenerate(@NonNull OcEngineEntityInstance entity) {
        entity.setHealth(OcEngineAmounts.min(
                OcEngineAmounts.add(entity.getHealth(), entity.getType().getHealthRegenerationRate()),
                entity.getType().getMaxHealth()));
        entity.setShield(OcEngineAmounts.min(
                OcEngineAmounts.add(entity.getShield(), entity.getType().getShieldRegenerationRate()),
                entity.getType().getMaxShield()));
        for (var battery : entity.getAntiBullet()) {
            battery.setCurrentPower(OcEngineAmounts.min(
                    OcEngineAmounts.add(battery.getCurrentPower(),
                            battery.getType().getPowerRegenerateRate()),
                    battery.getType().getMaxPower()));
        }
        for (var portal : entity.getPortals()) {
            portal.setFlow(OcEngineAmounts.min(
                    OcEngineAmounts.add(portal.getFlow(), portal.getType().getFlowRegenerationRate()),
                    portal.getType().getMaxFlow()));
        }
    }

    private void regenerate(@NonNull OcEngineBuildingInstance building) {
        // A construction-site body does not regenerate: only destruction removes it, so heal
        // would defeat the raid-the-site mechanic.
        if (building.isBuilding()) {
            return;
        }

        building.setHealth(OcEngineAmounts.min(
                OcEngineAmounts.add(building.getHealth(), building.getType().getHealthRegenerationRate()),
                building.getType().getMaxHealth()));
        building.setShield(OcEngineAmounts.min(
                OcEngineAmounts.add(building.getShield(), building.getType().getShieldRegenerationRate()),
                building.getType().getMaxShield()));
        for (var battery : building.getAntiBullet()) {
            battery.setCurrentPower(OcEngineAmounts.min(
                    OcEngineAmounts.add(battery.getCurrentPower(),
                            battery.getType().getPowerRegenerateRate()),
                    battery.getType().getMaxPower()));
        }
        for (var portal : building.getPortals()) {
            portal.setFlow(OcEngineAmounts.min(
                    OcEngineAmounts.add(portal.getFlow(), portal.getType().getFlowRegenerationRate()),
                    portal.getType().getMaxFlow()));
        }
    }

    @NonNull
    private List<OcEngineChunk> loadedChunks(@NonNull OcEngineDimension dimension) {
        List<OcEngineChunk> chunks = new ArrayList<>();
        for (io.github.sob1234509876.oc.engine.api.OcEngineApiChunk raw : dimension.getLoadedChunks()) {
            if (raw instanceof OcEngineChunk chunk) {
                chunks.add(chunk);
            }
        }
        return chunks;
    }
}
