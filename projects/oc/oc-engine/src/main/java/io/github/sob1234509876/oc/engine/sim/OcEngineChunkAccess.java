package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.OcEngine;
import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.OcEngineDimension;
import io.github.sob1234509876.oc.engine.OcEnginePreciseLocation;
import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;
import io.github.sob1234509876.oc.engine.api.gt.logistic.OcEngineApiPipeInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineInventoryInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBulletInstance;
import lombok.NonNull;
import lombok.experimental.UtilityClass;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

// Typed access to the chunk instance storage. The API chunk stores entities and bullets in one
// entities list (the API face only names the entity type; bullets ride along so the observable
// list pushes their spawn and death to the server like any other world change) and keeps
// buildings on the tile instance grid instead of a list. The simulation systems therefore go
// through this helper: it filters to the requested instance kind, walks the tile grid for
// buildings and hides the unchecked casts in one place.
@UtilityClass
public class OcEngineChunkAccess {

    // The live entity instances of the chunk, in list order. Bullets and foreign elements are
    // filtered out, so the result is safe to iterate while bullets spawn and die in the same tick.
    @NonNull
    public List<@NonNull OcEngineEntityInstance> entitiesIn(@NonNull OcEngineChunk chunk) {
        List<OcEngineEntityInstance> found = new ArrayList<>();
        for (Object element : chunk.getEntities()) {
            if (element instanceof OcEngineEntityInstance entity) {
                found.add(entity);
            }
        }
        return found;
    }

    // The flying bullets of the chunk, in list order.
    @NonNull
    public List<@NonNull OcEngineBulletInstance> bulletsIn(@NonNull OcEngineChunk chunk) {
        List<OcEngineBulletInstance> found = new ArrayList<>();
        for (Object element : chunk.getEntities()) {
            if (element instanceof OcEngineBulletInstance bullet) {
                found.add(bullet);
            }
        }
        return found;
    }

    // The buildings standing in the chunk, in tile grid order (ascending y, then x —
    // deterministic). Buildings live on the tile instances (getBuilding()) across their WHOLE
    // footprint (OcEngineChunk#placeBuilding), so this walk is the replacement for the old chunk
    // building list; the server's dirty tracking and every system iterate it. A body is
    // reported once, from its anchor tile and by the chunk registered as its back-reference:
    // the other footprint cells point at the same instance and must not list it again, and a
    // footprint cell reaching into this chunk from a neighbour belongs to that neighbour.
    @NonNull
    public static List<@NonNull OcEngineBuildingInstance> buildingsIn(@NonNull OcEngineChunk chunk) {
        List<OcEngineBuildingInstance> found = new ArrayList<>();
        for (int tileY = 0; tileY < OcEngineApiChunk.DEFAULT_HEIGHT; tileY++) {
            for (int tileX = 0; tileX < OcEngineApiChunk.DEFAULT_WIDTH; tileX++) {
                if (chunk.getTileInstance(tileX, tileY).getBuilding()
                        .orElse(null) instanceof OcEngineBuildingInstance building
                        && building.getChunk() == chunk
                        && Math.floorMod(building.getLocation().getX(), OcEngineApiChunk.DEFAULT_WIDTH)
                                == tileX
                        && Math.floorMod(building.getLocation().getY(), OcEngineApiChunk.DEFAULT_HEIGHT)
                                == tileY) {
                    found.add(building);
                }
            }
        }
        return found;
    }

    // The pipes attached to the inventories of the chunk's entities and buildings, in
    // deterministic order (entities first, then buildings; each inventory's pipes in list order).
    // Pipes stopped being chunk fields: an inventory owns the pipes whose output side it feeds,
    // and every live inventory belongs to an entity or a building standing in a loaded chunk.
    @NonNull
    public List<@NonNull OcEngineApiPipeInstance> pipesIn(@NonNull OcEngineChunk chunk) {
        Set<OcEngineApiPipeInstance> found = new LinkedHashSet<>();
        for (OcEngineEntityInstance entity : entitiesIn(chunk)) {
            collectPipes(entity.getInventories(), found);
        }
        for (OcEngineBuildingInstance building : buildingsIn(chunk)) {
            collectPipes(building.getInventories(), found);
        }
        return new ArrayList<>(found);
    }

    private static void collectPipes(
            @NonNull Iterable<? extends OcEngineApiInventoryInstance> inventories,
            @NonNull Set<OcEngineApiPipeInstance> out) {
        for (OcEngineApiInventoryInstance inventory : inventories) {
            if (inventory instanceof OcEngineInventoryInstance pack) {
                out.addAll(pack.getPipes());
            }
        }
    }

    // Whether a building's footprint covers the tile: every footprint cell holds the body
    // (OcEngineChunk#placeBuilding), so the lookup is one tile read. The shared movement ground
    // rule answers "impassable" for these tiles — bodies never walk through a building, and a
    // planned route steers around it instead of ramming it until the stall budget ends the order.
    public static boolean buildingOn(@NonNull OcEngineDimension dimension, int tileX, int tileY) {
        OcEngineChunk chunk = dimension.loadChunk(Math.floorDiv(tileX, OcEngineApiChunk.DEFAULT_WIDTH),
                Math.floorDiv(tileY, OcEngineApiChunk.DEFAULT_HEIGHT));
        return chunk.getTileInstance(Math.floorMod(tileX, OcEngineApiChunk.DEFAULT_WIDTH),
                Math.floorMod(tileY, OcEngineApiChunk.DEFAULT_HEIGHT)).getBuilding().isPresent();
    }

    // Adds a bullet to the chunk's entity list so the server push sees the spawn.
    @SuppressWarnings("unchecked")
    public void addBullet(@NonNull OcEngineChunk chunk, @NonNull OcEngineBulletInstance bullet) {
        ((List<Object>) (List<?>) chunk.getEntities()).add(bullet);
    }

    // Removes a bullet from the chunk's entity list; a no-op when the bullet is elsewhere.
    public void removeBullet(@NonNull OcEngineChunk chunk, @NonNull OcEngineBulletInstance bullet) {
        chunk.getEntities().remove(bullet);
    }

    // The chunk of the given global tile coordinate; negative coordinates round down.
    public long chunkOf(double worldCoordinate) {
        return (long) Math.floor(worldCoordinate / OcEngineApiChunk.DEFAULT_WIDTH);
    }

    // The dimension the loaded chunk belongs to. The chunk carries the back-reference its
    // dimension stamped on load, so the lookup is exact even for chunk (0,0) which every
    // dimension keeps loaded; the search fallback keeps custom chunks working until they are
    // stamped.
    @NonNull
    public OcEngineDimension dimensionOf(@NonNull OcEngine engine, @NonNull OcEngineChunk chunk) {
        OcEngineDimension stamped = chunk.getDimension();
        if (stamped != null) {
            return stamped;
        }
        for (OcEngineDimension dimension : engine.dimensions()) {
            if (dimension.isLoadedChunk(chunk.getX(), chunk.getY())) {
                return dimension;
            }
        }
        // The chunk lists of the dimensions are disjoint, so this is unreachable for live chunks.
        throw new IllegalStateException("chunk " + chunk.getX() + "," + chunk.getY()
                + " does not belong to any dimension");
    }

    // Moves the entity into dimension at the precise position, unloading it from its current
    // chunk first and loading the destination chunk on demand — the portal re-bucketing,
    // extracted so every cross chunk and cross dimension move shares one code path.
    public void place(@NonNull OcEngineEntityInstance entity, @NonNull OcEngineDimension dimension,
            double x, double y) {
        OcEngineChunk origin = entity.getChunk();
        if (origin != null) {
            origin.getEntities().remove(entity);
            entity.setChunk(null);
        }
        OcEngineChunk target = dimension.loadChunk(chunkOf(x), chunkOf(y));
        entity.setLocation(new OcEnginePreciseLocation(dimension, x, y));
        target.getEntities().add(entity);
        entity.setChunk(target);
    }
}
