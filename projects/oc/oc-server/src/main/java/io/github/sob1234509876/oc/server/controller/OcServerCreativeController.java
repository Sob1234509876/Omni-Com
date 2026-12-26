package io.github.sob1234509876.oc.server.controller;

import io.github.sob1234509876.oc.server.service.OcServerCreativeService;
import io.github.sob1234509876.oc.server.service.OcServerPlayerService;
import io.github.sob1234509876.osa.api.OsaApiUser;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// The creative mode endpoints. Read-only state plus four actions (give, build, spawn, kill);
// there is deliberately NO endpoint that switches creative mode — the switch is the player
// document's hand-edited creative boolean, and the staged bodies behind these actions reconcile
// the avatar type to it. The JSON bodies bind camelCase onto the nested payload classes; the
// response is a plain map body and the failures answer the shared description header contract
// (status code plus the header, never a JSON error body).
@Data
@NoArgsConstructor
@RequiredArgsConstructor
@RestController
public class OcServerCreativeController {

    @NonNull
    private OcServerCreativeService ocServerCreativeService;

    @NonNull
    private OcServerPlayerService ocServerPlayerService;

    // The creative state read: {"enabled": boolean, "entityId": long|null}. enabled mirrors the
    // live avatar body's type (the creative body type), entityId the avatar's api id. Read only
    // — a fresh hand-edit of the database flag shows up here after the next staged
    // reconciliation ran, not before.
    @GetMapping("/private/oc/creative")
    public ResponseEntity<Map<@NonNull String, @NonNull Object>> status(
            @AuthenticationPrincipal @NonNull OsaApiUser me) {
        var player = ocServerPlayerService.currentPlayer(me);
        return ocServerCreativeService.status(player);
    }

    // One creative give: {"itemName": string, "amount": string}. itemName is a registered item
    // type key, amount a natural number above zero; the answer reports the resulting total.
    @PostMapping("/private/oc/creative/give")
    public ResponseEntity<Map<@NonNull String, @NonNull Object>> give(
            @AuthenticationPrincipal @NonNull OsaApiUser me,
            @RequestBody @NonNull GiveBody body) {
        var player = ocServerPlayerService.currentPlayer(me);
        return ocServerCreativeService.give(player, body.getItemName(), body.getAmount());
    }

    // One creative build: {"buildingName": string, "dimensionId": long, "x": int, "y": int}.
    // The building stands on the next tick with no materials and no builder order; the site
    // verdict is the BUILD command's and the ownership bookkeeping is a finished build's.
    @PostMapping("/private/oc/creative/build")
    public ResponseEntity<Map<@NonNull String, @NonNull Object>> build(
            @AuthenticationPrincipal @NonNull OsaApiUser me,
            @RequestBody @NonNull BuildBody body) {
        var player = ocServerPlayerService.currentPlayer(me);
        return ocServerCreativeService.build(player, body.getBuildingName(),
                body.getDimensionId(), body.getX(), body.getY());
    }

    // One creative spawn: {"entityName": string, "dimensionId": long, "x": int, "y": int,
    // "count": int (optional, default 1, max 64)}. The answer lists the spawned ids.
    @PostMapping("/private/oc/creative/spawn")
    public ResponseEntity<Map<@NonNull String, @NonNull Object>> spawn(
            @AuthenticationPrincipal @NonNull OsaApiUser me,
            @RequestBody @NonNull SpawnBody body) {
        var player = ocServerPlayerService.currentPlayer(me);
        return ocServerCreativeService.spawn(player, body.getEntityName(),
                body.getDimensionId(), body.getX(), body.getY(), body.getCount());
    }

    // One creative kill: {"dimensionId": long, "x": double, "y": double}. The body at that
    // location (resolved exactly like the ATTACK command's target) dies on the next tick; the
    // answer carries its id. A player avatar of either type is refused.
    @PostMapping("/private/oc/creative/kill")
    public ResponseEntity<Map<@NonNull String, @NonNull Object>> kill(
            @AuthenticationPrincipal @NonNull OsaApiUser me,
            @RequestBody @NonNull KillBody body) {
        var player = ocServerPlayerService.currentPlayer(me);
        return ocServerCreativeService.kill(player, body.getDimensionId(), body.getX(),
                body.getY());
    }

    // The request payloads. The slots stay nullable so a missing field answers the shared 400
    // contract (the service validates), not Jackson's own error shape.
    @Data
    @NoArgsConstructor
    public static class GiveBody {

        @Nullable
        private String itemName;
        @Nullable
        private String amount;
    }

    @Data
    @NoArgsConstructor
    public static class BuildBody {

        @Nullable
        private String buildingName;
        @Nullable
        private Long dimensionId;
        @Nullable
        private Integer x;
        @Nullable
        private Integer y;
    }

    @Data
    @NoArgsConstructor
    public static class SpawnBody {

        @Nullable
        private String entityName;
        @Nullable
        private Long dimensionId;
        @Nullable
        private Integer x;
        @Nullable
        private Integer y;
        // Optional: absent binds null, the service defaults to 1 (max 64).
        @Nullable
        private Integer count;
    }

    @Data
    @NoArgsConstructor
    public static class KillBody {

        @Nullable
        private Long dimensionId;
        @Nullable
        private Double x;
        @Nullable
        private Double y;
    }

}
