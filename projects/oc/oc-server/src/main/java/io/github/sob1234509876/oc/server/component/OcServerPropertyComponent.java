package io.github.sob1234509876.oc.server.component;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import java.util.List;

@Data
@NoArgsConstructor
public class OcServerPropertyComponent {

    public static final String JWKS_PATH = "/.well-known/jwks.json";

    // Base URI of the OSA authentication server the JWKS keys are pulled from.
    private String osaBaseUri = "http://localhost:8080";

    // Fixed delay between two engine simulation ticks.
    private long tickRateMillis = 100;

    // Fixed delay between two persistence passes over the dirty sets and loaded chunk tiles.
    private long saveIntervalMillis = 30000;

    // FTP directory prefix every chunk tile file lives under.
    private String chunkFtpPathPrefix = "oc-chunk";

    // Maximum number of entity change lines one websocket entity-update frame carries. Sized
    // over the simulated army, not over a fixed page: ~250 simultaneously moving units produce
    // ~250 merged change lines per tick, so 128 capped every other line out of the frame (each
    // unit's position actually streamed at roughly half the tick rate, half the units per
    // frame). The collector's drain carries the overflow lines to the next tick untouched, so
    // the larger limit only widens the frame.
    private int snapshotBatchSize = 512;

    // Throttle for the order-update frames' progress refresh: progress moves every tick, so a
    // running order re-reports only every Nth tick (executing-order changes always push at once).
    // Raise it for quieter buses, lower it for smoother progress bars.
    private long orderProgressStrideTicks = 10;

    // Id of the single default world document the engine maps onto.
    private String worldId = "default";

    // Engine streaming budget: the chunks kept loaded across all dimensions before the chunk
    // loading system's LRU pass evicts the oldest untouched ones.
    private int maxLoadedChunks = 256;

    // Content plugins loaded into the engine registries right after engine.init(), in list order.
    // Every entry points at a jar (or class directory) built on the engine plus the plugin class
    // implementing OcEnginePlugin; a missing jar or class fails the start loudly, because a
    // silently missing content set is worse than a failed boot.
    @NonNull
    private List<@NonNull OcServerPluginSpec> plugins = List.of();

    // Folder scanned at boot for plugin jars, coexisting with the explicit plugins list above:
    // every *.jar whose manifest carries the Oc-Engine-Plugin-Class attribute is installed as a
    // content plugin and the folder's remaining jars ride along as shared dependencies. A
    // missing folder is skipped silently, so a deployment without a drop zone relies on the
    // plugins list alone.
    @NonNull
    private String pluginsFolder = "plugins";

}
