package io.github.sob1234509876.oc.engine.sim;

import io.github.sob1234509876.oc.engine.api.OcEngineApiChunk;

import io.github.sob1234509876.oc.engine.OcEngineChunk;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.turret.OcEngineBulletInstance;
import lombok.NonNull;
import lombok.experimental.UtilityClass;

import java.util.ArrayList;
import java.util.List;

/**
 * Typed access to the chunk entity list. The API chunk stores entities and bullets in one
 * {@code entities} list (the API face only names the entity type; bullets ride along so the
 * observable list pushes their spawn and death to the server like any other world change). The
 * simulation systems therefore go through this helper: it filters to the requested instance kind and
 * hides the unchecked casts in one place.
 */
@UtilityClass
public class OcEngineChunkAccess {

    /**
     * The live entity instances of the chunk, in list order. Bullets and foreign elements are
     * filtered out, so the result is safe to iterate while bullets spawn and die in the same tick.
     */
    @SuppressWarnings("unchecked")
    @NonNull
    public List<@NonNull OcEngineEntityInstance> entitiesIn(@NonNull OcEngineChunk chunk) {
        List<OcEngineEntityInstance> found = new ArrayList<>();
        for (Object element : (List<Object>) (List<?>) chunk.getEntities()) {
            if (element instanceof OcEngineEntityInstance entity) {
                found.add(entity);
            }
        }
        return found;
    }

    /** The flying bullets of the chunk, in list order. */
    @SuppressWarnings("unchecked")
    @NonNull
    public List<@NonNull OcEngineBulletInstance> bulletsIn(@NonNull OcEngineChunk chunk) {
        List<OcEngineBulletInstance> found = new ArrayList<>();
        for (Object element : (List<Object>) (List<?>) chunk.getEntities()) {
            if (element instanceof OcEngineBulletInstance bullet) {
                found.add(bullet);
            }
        }
        return found;
    }

    /** Adds a bullet to the chunk's entity list so the server push sees the spawn. */
    @SuppressWarnings("unchecked")
    public void addBullet(@NonNull OcEngineChunk chunk, @NonNull OcEngineBulletInstance bullet) {
        ((List<Object>) (List<?>) chunk.getEntities()).add(bullet);
    }

    /** Removes a bullet from the chunk's entity list; a no-op when the bullet is elsewhere. */
    @SuppressWarnings("unchecked")
    public void removeBullet(@NonNull OcEngineChunk chunk, @NonNull OcEngineBulletInstance bullet) {
        ((List<Object>) (List<?>) chunk.getEntities()).remove(bullet);
    }

    /** The chunk of the given global tile coordinate; negative coordinates round down. */
    public long chunkOf(double worldCoordinate) {
        return (long) Math.floor(worldCoordinate / OcEngineApiChunk.DEFAULT_WIDTH);
    }
}
