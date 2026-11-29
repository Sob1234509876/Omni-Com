package io.github.sob1234509876.oc.engine.api.render;

import lombok.NonNull;
import lombok.Value;

import java.util.regex.Pattern;

/**
 * The single color render instruction: one tile type painted with one flat color. This is the API
 * level contract class of the tile render pipeline (the engine emits instructions, the server ships
 * them as JSON, the client renders) — the same role {@link OcEngineApiEmptyRenderInstruction} plays
 * for the empty stream.
 *
 * <p>The JSON contract is pinned and must not drift:
 * <pre>{@code
 * {"type":"single-color","color":"#5a9e4b"}
 * }</pre>
 * {@code type} is the discriminator constant ({@link #TYPE}) the client dispatches on and
 * {@code color} is the {@code "#RRGGBB"} hex string. The instruction describes the look of one
 * <em>tile type</em>, not one placed tile: its position is expressed by the tile placement (the
 * chunk's {@code indices} grid, read against the {@code palette} order), and the client
 * instantiates the color per cell locally — so the instruction carries no coordinates and is
 * identical for every tile of the same type. The class stays a clean bean shape ({@code getType/
 * getColor}) so any JSON mapper serializes it without configuration; the API module deliberately
 * does not depend on a mapper itself.
 */
@Value
public class OcEngineApiSingleColorRenderInstruction implements OcEngineApiRenderInstruction {

    /** The {@code type} discriminator constant of the JSON contract; the client dispatches on it. */
    @NonNull
    public static final String TYPE = "single-color";

    /** The accepted color shape: {@code #} followed by exactly six hex digits. */
    private static final Pattern COLOR_FORMAT = Pattern.compile("#[0-9a-fA-F]{6}");

    /** The tile type fill color as a {@code "#RRGGBB"} hex string. */
    @NonNull
    String color;

    /**
     * Creates one instruction. Like the Lombok {@code @NonNull} checks, the color format is rejected
     * loudly at creation time and not patched later: {@code color} is part of the pinned JSON
     * contract, and a malformed string would render black on the client or break its parser — so a
     * broken caller fails at the call site with the offending value instead of corrupting the
     * client's renderer somewhere downstream.
     */
    private OcEngineApiSingleColorRenderInstruction(@NonNull String color) {
        if (color == null)
            throw new NullPointerException("color is marked @NonNull but is null");

        if (!COLOR_FORMAT.matcher(color).matches())
            throw new IllegalArgumentException("color must match \"#RRGGBB\" but is \""
                    + color + "\"");

        this.color = color;
    }

    /** The validated single color instruction of one tile type. */
    @NonNull
    public static OcEngineApiSingleColorRenderInstruction of(@NonNull String color) {
        return new OcEngineApiSingleColorRenderInstruction(color);
    }

    /** The {@code type} discriminator of the JSON contract, as a plain bean accessor. */
    @NonNull
    public String getType() {
        return TYPE;
    }

}
