package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineAmounts;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import lombok.NonNull;

import java.util.List;

/**
 * Phase 800: passive recovery, all arithmetic saturating ({@link io.github.sob1234509876.oc.googology.Natural}):
 * entity and building health and shield regenerate up to their type maximums, anti bullet batteries
 * recharge their power, portal instances refill their flow budget and pipe instances refill theirs.
 * Regeneration caps at the type maximum, so no amount can push a value past its ceiling.
 */
public final class OcEngineRegenerationSystem implements OcEngineSimulationSystem {

    @Override
    public @NonNull String name() {
        return "regeneration";
    }

    @Override
    public int order() {
        return 800;
    }

    @Override
    public void tick(@NonNull OcEngine engine) {
        for (OcEngineDimension dimension : engine.dimensions()) {
            for (OcEngineChunk chunk : loadedChunks(dimension)) {
                for (OcEngineEntityInstance entity : OcEngineChunkAccess.entitiesIn(chunk)) {
                    regenerate(entity);
                }
                for (io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuildingInstance rawBuilding : List.copyOf(chunk.getBuildings())) {
                    if (!(rawBuilding instanceof OcEngineBuildingInstance building)) {
                        continue;
                    }
                    regenerate(building);
                }
                for (var pipe : chunk.getPipes()) {
                    pipe.setFlow(OcEngineAmounts.min(
                            OcEngineAmounts.add(pipe.getFlow(), pipe.getType().getFlowRegeneration()),
                            pipe.getType().getMaxFlow()));
                }
            }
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
        building.setHealth(OcEngineAmounts.min(
                OcEngineAmounts.add(building.getHealth(), building.getType().getHealthRegenerateRate()),
                building.getType().getMaxHealth()));
        building.setShield(OcEngineAmounts.min(
                OcEngineAmounts.add(building.getShield(), building.getType().getShieldRegenerateRate()),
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
        List<OcEngineChunk> chunks = new java.util.ArrayList<>();
        for (OcEngineApiChunk raw : dimension.getLoadedChunks()) {
            if (raw instanceof OcEngineChunk chunk) {
                chunks.add(chunk);
            }
        }
        return chunks;
    }
}
