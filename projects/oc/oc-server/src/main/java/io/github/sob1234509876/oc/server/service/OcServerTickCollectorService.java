package io.github.sob1234509876.oc.server.service;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;

// Accumulates the change lines of one push cycle (and the dimension-less chunk/instruction frames)
// so the engine service can group them into websocket frames after the tick finished. Written from
// the engine/scheduler thread (dirty tracker listeners) and from REST threads (instruction
// lifecycle frames), drained by the scheduler thread — hence the synchronized merge map and the
// concurrent broadcast queue.
//
// Entity change line shape: {"id":n,"typeName":..,"kind":"add|set|remove","dimensionId":n,
// "x":..,"y":..,"rotation":..,"radius":..,"health":"..","shield":".."} (buildings carry
// x/y/width/height as tile integers and no rotation). Frame shapes are documented on
// OcServerEngineService.
//
// Final state merge. The change lines are keyed "entity:<id>" / "building:<id>" and a later line
// for a known key replaces the earlier one wholesale, so each id drains exactly once per push
// cycle carrying its final state. This is what keeps a cross chunk move from flickering on the
// client: the per chunk diff reports the mover as remove (old chunk) and add (new chunk) in the
// same cycle, and two frames in that order would make the client's applyChange("remove") delete
// the body and drop its selection before the re-add. Merged, the client receives one line with
// the arrival position and its selection survives. The first kind survives the same way: a line
// pair that starts from add/set and ends in remove still drains as one remove (the id genuinely
// left the world), so no stale body survives either direction. Batch truncation cannot split a
// pair anymore — one merged entry is one drain unit. Order across different ids is not promised.
@Data
@NoArgsConstructor
public class OcServerTickCollectorService {

    public static final String KIND_ADD = "add";
    public static final String KIND_SET = "set";
    public static final String KIND_REMOVE = "remove";

    // The merged change lines of the current push cycle in first-touch order, keyed by the
    // "entity:<id>" / "building:<id>" line identity (id spaces are shared across the kinds, the
    // prefix keeps the namespaces apart anyway). Entity and building lines share one map, so a
    // mixed cycle drains as one interleaved stream like the old queue did.
    @NonNull
    private LinkedHashMap<@NonNull String, @NonNull Map<@NonNull String, @NonNull Object>> entityChanges = new LinkedHashMap<>();

    // Chunk-loaded and instruction-update frames waiting to be pushed; dimension-less broadcasts.
    @NonNull
    private ConcurrentLinkedQueue<@NonNull Map<@NonNull String, @NonNull Object>> broadcastFrames = new ConcurrentLinkedQueue<>();

    // Records one entity (or bullet-free) change; health/shield are the decimal strings the DTO
    // carries so the client never re-derives them, radius rides along so the client draws
    // selection circles without a type lookup.
    public void entityChange(long dimensionId, long id, @NonNull String typeName, @NonNull String kind,
            double x, double y, double rotation, double radius, @NonNull String health,
            @NonNull String shield) {
        var line = new LinkedHashMap<String, Object>();

        line.put("id", id);
        line.put("typeName", typeName);
        line.put("kind", kind);
        line.put("dimensionId", dimensionId);
        line.put("x", x);
        line.put("y", y);
        line.put("rotation", rotation);
        line.put("radius", radius);
        line.put("health", health);
        line.put("shield", shield);

        merge("entity:" + id, line);
    }

    // Records one building change; positions are tile integers plus the type footprint.
    public void buildingChange(long dimensionId, long id, @NonNull String typeName, @NonNull String kind,
            long x, long y, int width, int height, @NonNull String health, @NonNull String shield) {
        var line = new LinkedHashMap<String, Object>();

        line.put("id", id);
        line.put("typeName", typeName);
        line.put("kind", kind);
        line.put("dimensionId", dimensionId);
        line.put("x", x);
        line.put("y", y);
        line.put("width", width);
        line.put("height", height);
        line.put("health", health);
        line.put("shield", shield);

        merge("building:" + id, line);
    }

    // Last line wins per key: the replacement carries the final state, so the drain sees one
    // entry per id no matter how often it changed within the cycle.
    private void merge(@NonNull String key, @NonNull Map<@NonNull String, @NonNull Object> line) {
        synchronized (entityChanges) {
            entityChanges.put(key, line);
        }
    }

    // Records the first-seen frame of a freshly loaded chunk.
    public void chunkLoaded(long dimensionId, long x, long y) {
        var frame = new LinkedHashMap<String, Object>();

        frame.put("event", "chunk");
        frame.put("dimensionId", dimensionId);
        frame.put("x", x);
        frame.put("y", y);

        broadcastFrames.add(frame);
    }

    // Records an instruction lifecycle frame (state is "registered" or "cancelled").
    public void instructionChanged(@NonNull String name, @NonNull String state) {
        var frame = new LinkedHashMap<String, Object>();

        frame.put("event", "instruction-update");
        frame.put("name", name);
        frame.put("state", state);

        broadcastFrames.add(frame);
    }

    // Takes up to limit merged change lines for this tick's entity-update frame; the rest stays
    // queued for the next tick so a hot tick cannot produce arbitrarily large frames. An id never
    // splits across two drains: its single entry is taken or left whole.
    @NonNull
    public List<@NonNull Map<@NonNull String, @NonNull Object>> drainEntityChanges(int limit) {
        var out = new ArrayList<Map<String, Object>>();

        synchronized (entityChanges) {
            var lines = entityChanges.entrySet().iterator();
            while (out.size() < limit && lines.hasNext()) {
                out.add(lines.next().getValue());
                lines.remove();
            }
        }

        return out;
    }

    // Takes every queued broadcast frame (chunk loads, instruction lifecycle).
    @NonNull
    public List<@NonNull Map<@NonNull String, @NonNull Object>> drainBroadcastFrames() {
        var out = new ArrayList<Map<String, Object>>();

        Map<String, Object> frame;
        while ((frame = broadcastFrames.poll()) != null) {
            out.add(frame);
        }

        return out;
    }

}
