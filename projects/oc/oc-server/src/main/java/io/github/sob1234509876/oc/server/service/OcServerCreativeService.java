package io.github.sob1234509876.oc.server.service;

import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiBuilding;
import io.github.sob1234509876.oc.engine.api.gt.OcEngineApiEntity;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItem;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuilding;
import io.github.sob1234509876.oc.engine.gt.OcEngineBuildingInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntity;
import io.github.sob1234509876.oc.engine.gt.OcEngineEntityInstance;
import io.github.sob1234509876.oc.engine.gt.OcEngineItem;
import io.github.sob1234509876.oc.engine.sim.OcEngineCombatSystem;
import io.github.sob1234509876.oc.googology.api.OcGggBigIntegerNumber;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayer;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

// The creative mode side the controller delegates to. There is NO endpoint that switches
// creative mode: the switch is the player document's hand-edited creative boolean, and this
// service's mutating endpoints only act on what the avatar already reconciles to — each staged
// body first brings the caller's avatar type in line with the flag the record carried
// (reconcileAvatarType on the engine thread), then answers the gate. The state changes run on
// the engine thread through the staged-task hand-off the commands use (submitStaged — the next
// tick's task drain runs it) and the request thread waits bounded for the result the endpoint
// must answer with (the placed building's id, the spawned ids, the item total). Kill resolves
// its target like a case ATTACK and stages reconcile + the combat system's kill.
// OcServerCommandRejected becomes the shared error contract: the status code plus the
// description header, never a JSON error body.
//
// The creative gate ("creative mode is off") is checked twice by design: once on the request
// thread (the fast rejection — only when BOTH the record's flag and the live avatar say normal,
// because a flag-only mismatch is exactly what the staged reconciliation exists to fix) and
// once inside the staged body on the engine thread after the reconciliation (authoritative).
@Slf4j
@Data
@NoArgsConstructor
@RequiredArgsConstructor
public class OcServerCreativeService {

    // How long a request thread waits for the staged body to run on the engine thread. The tick
    // rate is 100 ms in production, so this only trips when the tick loop is wedged — better a
    // 503 than a request thread parked forever on a dead engine.
    private static final long HANDOFF_TIMEOUT_MILLIS = 10_000L;

    @NonNull
    private OcServerEngineService ocServerEngineService;

    // The creative state read: the caller's live avatar body's type IS the effective state (the
    // record's flag is the switch, applied by the staged reconciliations). entityId is the
    // avatar's api id, null when no body of the player stands in a loaded chunk.
    public ResponseEntity<Map<@NonNull String, @NonNull Object>> status(@NonNull OcServerApiPlayer me) {
        var avatarId = ocServerEngineService.ownedEntityIdOf(me.getId());

        var out = new LinkedHashMap<String, Object>();
        out.put("enabled", avatarId != null && ocServerEngineService.isCreativeAvatar(me.getId()));
        out.put("entityId", avatarId);
        return ResponseEntity.ok(out);
    }

    // The creative give: itemName must be a registered item type key, amount a natural number
    // above zero. The staged body reconciles the avatar type to the record's flag, then merges
    // into the avatar's first inventory and reports the resulting total (what actually fit — a
    // full inventory answers the real total, not the ask).
    public ResponseEntity<Map<@NonNull String, @NonNull Object>> give(@NonNull OcServerApiPlayer me,
            String itemName, String amount) {
        if (itemName == null || itemName.isBlank())
            return reject(OcServerCommandRejected.badRequest("itemName is required"));

        var registered = ocServerEngineService.getEngine().registryOf(OcEngineApiItem.class)
                .get(itemName);

        if (!(registered instanceof OcEngineItem item))
            return reject(OcServerCommandRejected.notFound("item '" + itemName + "' not found"));

        if (amount == null || amount.isBlank())
            return reject(OcServerCommandRejected.badRequest("amount is required"));

        BigInteger value;

        try {
            value = new BigInteger(amount);
        } catch (@NonNull NumberFormatException e) {
            return reject(OcServerCommandRejected.badRequest(
                    "amount '" + amount + "' is not a natural number"));
        }

        if (value.signum() <= 0)
            return reject(OcServerCommandRejected.badRequest(
                    "amount '" + amount + "' must be above zero"));

        if (creativelyOff(me))
            return reject(OcServerCommandRejected.badRequest("creative mode is off"));

        return answer(() -> onTickThread(() -> ocServerEngineService.creativeGive(me.getId(),
                me.isCreative(), item, OcGggBigIntegerNumber.of(value))));
    }

    // The creative build: instant, material free, but the site verdict is the BUILD command's.
    // buildingName must be a registered building type key; the chunk holding the site must be
    // loaded (the engine's site gate leaves unloaded ground unrestricted, so this gate keeps the
    // verdict meaningful).
    public ResponseEntity<Map<@NonNull String, @NonNull Object>> build(@NonNull OcServerApiPlayer me,
            String buildingName, Long dimensionId, Integer x, Integer y) {
        if (buildingName == null || buildingName.isBlank())
            return reject(OcServerCommandRejected.badRequest("buildingName is required"));

        var registered = ocServerEngineService.getEngine().registryOf(OcEngineApiBuilding.class)
                .get(buildingName);

        if (!(registered instanceof OcEngineBuilding type))
            return reject(OcServerCommandRejected.notFound(
                    "building '" + buildingName + "' not found"));

        if (dimensionId == null)
            return reject(OcServerCommandRejected.badRequest("dimensionId is required"));

        if (x == null || y == null)
            return reject(OcServerCommandRejected.badRequest("x and y are required"));

        if (creativelyOff(me))
            return reject(OcServerCommandRejected.badRequest("creative mode is off"));

        return answer(() -> onTickThread(() -> ocServerEngineService.creativeBuild(me.getId(),
                me.isCreative(), type, dimensionId, x, y)));
    }

    // The creative spawn: a registered entity type key that is not one of the two player body
    // types. count defaults to 1 and caps at 64; the answer lists the ids that actually placed
    // (passable ground short of count answers short).
    public ResponseEntity<Map<@NonNull String, @NonNull Object>> spawn(@NonNull OcServerApiPlayer me,
            String entityName, Long dimensionId, Integer x, Integer y, Integer count) {
        if (entityName == null || entityName.isBlank())
            return reject(OcServerCommandRejected.badRequest("entityName is required"));

        var registered = ocServerEngineService.getEngine().registryOf(OcEngineApiEntity.class)
                .get(entityName);

        if (!(registered instanceof OcEngineEntity type))
            return reject(OcServerCommandRejected.notFound(
                    "entity '" + entityName + "' not found"));

        if (OcServerEngineService.PLAYER_ENTITY_KEY.equals(type.getNameKey())
                || OcServerEngineService.CREATIVE_PLAYER_ENTITY_KEY.equals(type.getNameKey()))
            return reject(OcServerCommandRejected.badRequest(
                    "'" + entityName + "' is a player body type"));

        if (dimensionId == null)
            return reject(OcServerCommandRejected.badRequest("dimensionId is required"));

        if (x == null || y == null)
            return reject(OcServerCommandRejected.badRequest("x and y are required"));

        int wanted = count == null ? 1 : count;

        if (wanted < 1 || wanted > 64)
            return reject(OcServerCommandRejected.badRequest(
                    "count must be between 1 and 64"));

        if (creativelyOff(me))
            return reject(OcServerCommandRejected.badRequest("creative mode is off"));

        return answer(() -> {
            var ids = onTickThread(() -> ocServerEngineService.creativeSpawn(me.getId(),
                    me.isCreative(), type, dimensionId, x, y, wanted));

            var out = new LinkedHashMap<String, Object>();
            out.put("entityIds", ids);
            return out;
        });
    }

    // The creative kill: the target resolves on the request thread the same way a case ATTACK
    // does (the nearest body in contact range, else the footprint under the coordinates) and the
    // staged body reconciles the avatar type to the record's flag, re-checks the gate and drives
    // the combat system's kill — the exact death path, invulnerability ignored. The answer is
    // submit-time knowledge (the target's id). A player avatar of either type is refused:
    // creative actions never remove a player's body.
    public ResponseEntity<Map<@NonNull String, @NonNull Object>> kill(@NonNull OcServerApiPlayer me,
            Long dimensionId, Double x, Double y) {
        if (dimensionId == null)
            return reject(OcServerCommandRejected.badRequest("dimensionId is required"));

        if (x == null || y == null)
            return reject(OcServerCommandRejected.badRequest("x and y are required"));

        // The gate comes before the target lookup: with creative mode off the answer is "off",
        // never a "no target" that only reflects what stands at the coordinates.
        if (creativelyOff(me))
            return reject(OcServerCommandRejected.badRequest("creative mode is off"));

        return answer(() -> {
            var target = ocServerEngineService.targetAt(dimensionId, x, y);

            if (target == null)
                throw OcServerCommandRejected.notFound("no target at (" + x + ", " + y + ")");

            if (target instanceof OcEngineEntityInstance body
                    && (OcServerEngineService.PLAYER_ENTITY_KEY.equals(body.getType().getNameKey())
                    || OcServerEngineService.CREATIVE_PLAYER_ENTITY_KEY.equals(body.getType().getNameKey())))
                throw OcServerCommandRejected.badRequest("a player avatar cannot be killed");

            long id = OcServerEngineService.apiId(target.getId());
            onTickThread(() -> {
                ocServerEngineService.reconcileAvatarType(me.getId(), me.isCreative());

                if (!ocServerEngineService.isCreativeAvatar(me.getId()))
                    throw OcServerCommandRejected.badRequest("creative mode is off");

                if (target instanceof OcEngineEntityInstance entity)
                    OcEngineCombatSystem.kill(entity);
                else if (target instanceof OcEngineBuildingInstance building)
                    OcEngineCombatSystem.kill(building);
                return null;
            });

            var out = new LinkedHashMap<String, Object>();
            out.put("id", id);
            return out;
        });
    }

    // The request-thread fast path of the creative gate: only a player whose record says normal
    // AND whose live avatar is normal is definitively off. A flag-only mismatch (the database
    // was hand-edited) is not a rejection here — the staged reconciliation exists to bring the
    // avatar in line, and the staged body gives the authoritative verdict.
    private boolean creativelyOff(@NonNull OcServerApiPlayer me) {
        return !me.isCreative() && !ocServerEngineService.isCreativeAvatar(me.getId());
    }

    // Hands a result-bearing body to the engine thread through the staged-task queue and waits
    // bounded. A OcServerCommandRejected thrown inside the staged body (the authoritative
    // creative gate after the reconciliation, the site verdict, the no-avatar refusals)
    // surfaces here unchanged so the mapping keeps the shared error contract.
    private <T> T onTickThread(@NonNull Supplier<T> body) {
        var done = new CompletableFuture<T>();

        ocServerEngineService.submitStaged(() -> {
            try {
                done.complete(body.get());
            } catch (@NonNull Throwable t) {
                done.completeExceptionally(t);
            }
        });

        try {
            return done.get(HANDOFF_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS);
        } catch (@NonNull TimeoutException e) {
            throw new OcServerCommandRejected(503,
                    "the engine did not accept the creative action in time");
        } catch (@NonNull ExecutionException e) {
            if (e.getCause() instanceof OcServerCommandRejected rejected)
                throw rejected;
            throw new IllegalStateException("creative action failed on the engine thread",
                    e.getCause());
        } catch (@NonNull InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new OcServerCommandRejected(503, "the creative action wait was interrupted");
        }
    }

    // Runs the staged call and maps a rejection to the shared contract (status + description).
    @NonNull
    private ResponseEntity<Map<@NonNull String, @NonNull Object>> answer(
            @NonNull Supplier<Map<@NonNull String, @NonNull Object>> body) {
        try {
            return ResponseEntity.ok(body.get());
        } catch (@NonNull OcServerCommandRejected e) {
            return reject(e);
        }
    }

    @NonNull
    private static ResponseEntity<Map<@NonNull String, @NonNull Object>> reject(
            @NonNull OcServerCommandRejected e) {
        log.info("Rejected a creative request: {}", e.getMessage());
        return ResponseEntity.status(e.getStatus())
                .header("description", e.getMessage())
                .build();
    }

}
