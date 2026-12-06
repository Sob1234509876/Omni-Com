package io.github.sob1234509876.oc.server.service;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;

// Accumulates the change lines of one tick (and the dimension-less chunk/instruction frames) so
// the engine service can group them into websocket frames after the tick finished. Written from
// the engine/scheduler thread (dirty tracker listeners) and from REST threads (instruction
// lifecycle frames), drained by the scheduler thread — hence the concurrent queues.
//
// Entity change line shape: {"id":n,"typeName":..,"kind":"add|set|remove","dimensionId":n,
// "x":..,"y":..,"rotation":..,"radius":..,"health":"..","shield":".."} (buildings carry
// x/y/width/height as tile integers and no rotation). Frame shapes are documented on
// OcServerEngineService.
@Data
@NoArgsConstructor
@Service
public class OcServerTickCollectorService {

    public static final String KIND_ADD = "add";
    public static final String KIND_SET = "set";
    public static final String KIND_REMOVE = "remove";

    @NonNull
    private ConcurrentLinkedQueue<@NonNull Map<@NonNull String, @NonNull Object>> entityChanges = new ConcurrentLinkedQueue<>();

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

        entityChanges.add(line);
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

        entityChanges.add(line);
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

    // Takes up to limit change lines for this tick's entity-update frame; the rest stays queued
    // for the next tick so a hot tick cannot produce arbitrarily large frames.
    @NonNull
    public List<@NonNull Map<@NonNull String, @NonNull Object>> drainEntityChanges(int limit) {
        var out = new ArrayList<Map<String, Object>>();

        while (out.size() < limit) {
            // Queue#poll is nullable even with a @NonNull element type; null means "drained".
            @Nullable Map<@NonNull String, @NonNull Object> line = entityChanges.poll();

            if (line == null)
                break;

            out.add(line);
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
