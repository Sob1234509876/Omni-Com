package io.github.sob1234509876.oc.server.api.command;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.NonNull;

import java.util.Locale;

/**
 * The command vocabulary the game engine accepts. Each constant pairs with a
 * fixed payload slot set on {@link OcApiCommand}; see its javadoc for the
 * per-type exactly-one semantics.
 *
 * <p>The JSON form is the kebab-case wire name ({@code "move"}, {@code
 * "attack-move"}, {@code "instruction-set"}, {@code "board"}, {@code
 * "debark"}, ...), produced by {@link #json()} and consumed by {@link
 * #fromJson(String)}; the deserializer also accepts the legacy uppercase
 * underscore spelling ({@code "ATTACK_MOVE"}) so documents written before the
 * kebab convention keep binding.
 */
public enum OcApiCommandType {
    MOVE,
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
    BOARD,
    DEBARK,
    INSTRUCTION_SET,
    INSTRUCTION_CANCEL;

    /** The kebab-case JSON wire name: lowercase constant with underscores as hyphens. */
    @JsonValue
    public String json() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /**
     * Resolves the JSON wire name back to the constant: kebab-case is canonical, the legacy
     * uppercase underscore spelling maps through the same normalization. Unknown names fail
     * loudly (Jackson turns this into a 400-binding error, nothing silently defaults).
     */
    @JsonCreator
    public static OcApiCommandType fromJson(@NonNull String json) {
        var normalized = json.trim().toUpperCase(Locale.ROOT).replace('-', '_');

        try {
            return valueOf(normalized);
        } catch (@NonNull IllegalArgumentException unknown) {
            throw new IllegalArgumentException(
                    "unknown command type '" + json + "' (expected a kebab-case OcApiCommandType)");
        }
    }

}
