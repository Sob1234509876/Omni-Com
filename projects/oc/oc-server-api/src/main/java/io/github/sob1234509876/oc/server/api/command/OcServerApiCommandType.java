package io.github.sob1234509876.oc.server.api.command;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.NonNull;

import java.util.Locale;

// The command vocabulary the game engine accepts. Each constant pairs with a fixed payload slot
// set on OcServerApiCommand; see its comment for the per-type exactly-one semantics.
//
// The JSON form is the kebab-case wire name ("move", "attack-move", "instruction-set", "board",
// "debark", ...), produced by json() and consumed by fromJson(String); the deserializer also
// accepts the legacy uppercase underscore spelling ("ATTACK_MOVE") so documents written before
// the kebab convention keep binding.
public enum OcServerApiCommandType {
    MOVE,
    // A move for a group: every listed entity gets its own formation slot around the target point
    // (one MOVE per entity is how a formation was sent before; this is the server-side version,
    // where the slots are placed on ground the engine knows is walkable).
    MOVE_GROUP,
    BUILD,
    PRODUCE,
    ATTACK,
    ATTACK_MOVE,
    TRAIN,
    ACTION,
    TRANSFER,
    LOAD,
    UNLOAD,
    PORTAL,
    ENTER_PORTAL,
    BOARD,
    DEBARK,
    INSTRUCTION_SET,
    INSTRUCTION_CANCEL,
    PAUSE_ORDERS,
    RESUME_ORDERS,
    CANCEL_ORDERS;

    // The kebab-case JSON wire name: lowercase constant with underscores as hyphens.
    @JsonValue
    public String json() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    // Resolves the JSON wire name back to the constant: kebab-case is canonical, the legacy
    // uppercase underscore spelling maps through the same normalization. Unknown names fail
    // loudly (Jackson turns this into a 400-binding error, nothing silently defaults).
    @JsonCreator
    public static OcServerApiCommandType fromJson(@NonNull String json) {
        var normalized = json.trim().toUpperCase(Locale.ROOT).replace('-', '_');

        try {
            return valueOf(normalized);
        } catch (@NonNull IllegalArgumentException unknown) {
            throw new IllegalArgumentException(
                    "unknown command type '" + json + "' (expected a kebab-case OcServerApiCommandType)");
        }
    }

}
