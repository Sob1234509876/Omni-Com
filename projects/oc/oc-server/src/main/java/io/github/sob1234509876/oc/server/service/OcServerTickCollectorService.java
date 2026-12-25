package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.server.api.entity.OcServerApiPortal;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;

// The broadcast-frame collector: dimension-less frames that carry no entity rows —
// chunk-loaded notifications, portal placements and instruction lifecycle. (The former
// per-tick change lines were retired with the entity-update frame: position/facing and detail
// changes alike travel as entity-changed ids, assembled in OcServerEngineService.pushFrames
// from the dirty tracker's per-tick diff, and the client pulls the rows by id.)
//
// Written from the engine/scheduler thread (dirty tracker listeners) and from REST threads
// (instruction lifecycle frames), drained by the scheduler thread — hence the concurrent
// broadcast queue.
//
// Portal update frame: one frame per placed portal placement/destination change (每个门一帧，
// 不挤 entity-update——该帧已退役，门帧仍独立)。
@Data
@NoArgsConstructor
public class OcServerTickCollectorService {

    // Chunk-loaded and instruction-update frames waiting to be pushed; dimension-less broadcasts.
    @NonNull
    private ConcurrentLinkedQueue<@NonNull Map<@NonNull String, @NonNull Object>> broadcastFrames = new ConcurrentLinkedQueue<>();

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

    // Takes every queued broadcast frame (chunk loads, instruction lifecycle).
    @NonNull
    public List<@NonNull Map<@NonNull String, @NonNull Object>> drainBroadcastFrames() {
        var out = new ArrayList<@NonNull Map<@NonNull String, @NonNull Object>>();

        Map<String, Object> frame;
        while ((frame = broadcastFrames.poll()) != null) {
            out.add(frame);
        }

        return out;
    }

    // Records one portal placement/destination/flow change as its own broadcast frame (portals are
    // world objects like buildings but rare, so a dedicated event keeps the other frames lean).
    // The destination slots are nullable — a gate placed but not yet linked carries nulls and
    // the client renders it as inert. The flow slots are the decimal integer strings of the
    // quantized budget (null on a frame the tracker never fills).
    public void portalChange(long dimensionId, long id, @NonNull String typeName,
            @NonNull String kind, long x, long y,
            Long destinationDimensionId, Long destinationX, Long destinationY,
            @Nullable String flow, @Nullable String maxFlow) {
        var frame = new LinkedHashMap<String, Object>();

        frame.put("event", "portal-update");
        frame.put(OcServerApiPortal.ID_FIELD, id);
        frame.put(OcServerApiPortal.TYPE_NAME_FIELD, typeName);
        frame.put("kind", kind);
        frame.put(OcServerApiPortal.DIMENSION_ID_FIELD, dimensionId);
        frame.put(OcServerApiPortal.X_FIELD, x);
        frame.put(OcServerApiPortal.Y_FIELD, y);
        frame.put(OcServerApiPortal.DESTINATION_DIMENSION_ID_FIELD, destinationDimensionId);
        frame.put(OcServerApiPortal.DESTINATION_X_FIELD, destinationX);
        frame.put(OcServerApiPortal.DESTINATION_Y_FIELD, destinationY);
        frame.put(OcServerApiPortal.FLOW_FIELD, flow);
        frame.put(OcServerApiPortal.MAX_FLOW_FIELD, maxFlow);

        broadcastFrames.add(frame);
    }

}
