package io.github.sob1234509876.oc.engine;

import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableList;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.OcEngineApiDimension;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiWeather;
import io.github.sob1234509876.oc.engine.gt.OcEnginePortalInstance;
import io.github.sob1234509876.oc.engine.sim.OcEngineNoiseChunkGenerator;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

// Implementation of OcEngineApiDimension: one named world layer that stores its loaded chunks and
// generates missing ones from its seeded noise generator. Chunks are kept in a LinkedHashMap, so
// the iteration order of the loaded set is deterministic, which the snapshot and every simulation
// system rely on.
@Data
public class OcEngineDimension implements OcEngineApiDimension {

    @NonNull
    private String nameKey;

    @NonNull
    private String descriptionKey;

    private final long creationTime;

    @NonNull
    private OcEngineApiWeather weather;

    private long time;

    // Seeded terrain source for chunks that are not loaded yet; never null after construction.
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @NonNull
    private OcEngineNoiseChunkGenerator generator;

    // Loaded chunks keyed by packed chunk coordinate; insertion ordered for determinism.
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @NonNull
    private Map<Long, OcEngineApiChunk> chunks = new LinkedHashMap<>();

    // The portals placed in this dimension through the engine's spawn entry (OcEngineInstances
    // spawnPortal), in placement order for determinism. A portal stands on tiles like a building
    // but never enters a chunk list, so this dimension level list is the one enumeration the
    // snapshot, the server frame path and the portal command resolution share. The concrete
    // instance type is deliberate: the portal anchor (getLocation) lives on the implementation,
    // not on the API face.
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @NonNull
    private OccObservableList<@NonNull OcEnginePortalInstance> portals = Occ.list();

    @Override
    public boolean isLoadedChunk(long chunkX, long chunkY) {
        return chunks.containsKey(pack(chunkX, chunkY));
    }

    @Override
    public @NonNull OcEngineChunk loadChunk(long chunkX, long chunkY) {
        long key = pack(chunkX, chunkY);
        OcEngineApiChunk loaded = chunks.get(key);
        if (loaded instanceof OcEngineChunk chunk) {
            return chunk;
        }
        OcEngineChunk generated = generator.generate(this, chunkX, chunkY);
        stamp(generated);
        chunks.put(key, generated);
        return generated;
    }

    @Override
    public void setChunk(long chunkX, long chunkY, @NonNull OcEngineApiChunk chunk) {
        stamp(chunk);
        chunks.put(pack(chunkX, chunkY), chunk);
    }

    // Engine internal eviction entry: drops the chunk from the loaded set so isLoadedChunk turns
    // false and the noise generator (or the server's FTP layer) regenerates the data on demand.
    // Callers must ensure the chunk carries nothing alive — no entities, no buildings, no pipes;
    // the LRU pass of the chunk loading system is the sanctioned caller.
    public void unloadChunk(long chunkX, long chunkY) {
        chunks.remove(pack(chunkX, chunkY));
    }

    // Stamps the owning dimension onto a chunk so dimensionOf resolves exactly.
    private void stamp(@NonNull OcEngineApiChunk chunk) {
        if (chunk instanceof OcEngineChunk concrete) {
            concrete.setDimension(this);
        }
    }

    // The loaded chunk collection in deterministic (insertion) order; the simulation systems
    // iterate this instead of the key set so the phase order never depends on hashing.
    @NonNull
    public Collection<OcEngineApiChunk> getLoadedChunks() {
        return chunks.values();
    }

    // Packed chunk coordinate key; the low 32 bits carry y, the high 32 bits x, which keeps
    // negative coordinates distinguishable.
    public static long pack(long chunkX, long chunkY) {
        return (chunkX << 32) | (chunkY & 0xFFFFFFFFL);
    }
}
