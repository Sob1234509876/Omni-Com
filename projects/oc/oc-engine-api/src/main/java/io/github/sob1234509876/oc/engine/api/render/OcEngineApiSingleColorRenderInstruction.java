package io.github.sob1234509876.oc.engine.api.render;

import lombok.NonNull;
import lombok.Value;
import org.jetbrains.annotations.Range;

import java.util.List;

/**
 * A type-level render instruction that draws the subject as one solid color — the degenerate
 * animation script: no sprites, no surrounding commands, nothing to loop. It exists so simple
 * content (terrain tiles above all) can carry a look without art assets; clients switch on
 * {@link #getType()} and fill the shape with {@link #getColor()} instead of playing the script.
 *
 * <p>JSON shape (serializable as-is): {@code {"type":"single-color","color":"#RRGGBB",
 * "sprites":[],"beforeMainRender":[],"afterMainRender":[],"loops":1}} — clients keyed on
 * {@code type} may ignore the script fields.</p>
 */
@SuppressWarnings("ClassCanBeRecord")
@Value
public class OcEngineApiSingleColorRenderInstruction implements OcEngineApiRenderInstruction {

    /** Client-side discriminator, mirroring the {@link OcEngineApiRenderCommand} convention. */
    public static final String TYPE = "single-color";

    @NonNull
    String color;

    /** Creates the instruction; the color must be an exact {@code #RRGGBB} hex literal. */
    @NonNull
    public static OcEngineApiSingleColorRenderInstruction of(@NonNull String color) {
        // Contract strings break at the call site, never downstream at the client.
        if (!color.matches("#[0-9a-fA-F]{6}")) {
            throw new IllegalArgumentException("color '" + color + "' is not a #RRGGBB literal");
        }
        return new OcEngineApiSingleColorRenderInstruction(color);
    }

    /** The client-side discriminator, mirroring the render-command convention. */
    @NonNull
    public String getType() {
        return TYPE;
    }

    @Override
    @NonNull
    public List<@NonNull String> getSprites() {
        return List.of();
    }

    @Override
    @NonNull
    public List<@NonNull OcEngineApiRenderCommand> getBeforeMainRender() {
        return List.of();
    }

    @Override
    @NonNull
    public List<@NonNull OcEngineApiRenderCommand> getAfterMainRender() {
        return List.of();
    }

    @Override
    @Range(from = 0, to = Integer.MAX_VALUE)
    public int getLoops() {
        // A static fill has nothing to repeat; one pass is the honest statement.
        return 1;
    }
}
