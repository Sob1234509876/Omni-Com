package io.github.sob1234509876.oc.engine.api.instruction;

/**
 * Marker interface for standing instructions: persistent strategies that stay
 * registered with the engine and are re-evaluated every tick.
 *
 * <p>The pattern mirrors the render package ({@code OcEngineApiRenderInstruction}):
 * the API layer only carries the contract as a marker plus data getters, while the
 * engine interprets it. Concretely, the engine's instruction system evaluates every
 * registered instruction once per tick and automatically issues concrete
 * {@code OcEngineApiTask}s on its behalf; callers never schedule those tasks
 * themselves.</p>
 *
 * <p>Instructions live in the registry map returned by
 * {@link io.github.sob1234509876.oc.engine.api.OcEngineApiEngine#getRegistries()},
 * stored under this interface's {@code Class} as the map key (the convenience accessor
 * is {@link io.github.sob1234509876.oc.engine.api.OcEngineApiEngine#getInstructions()}).
 * The registry itself is keyed by instruction name, so the name doubles as the
 * cancellation handle: removing an entry by name cancels the standing strategy.</p>
 *
 * @see OcEngineApiInstructionMode
 * @see OcEngineApiLogisticInstruction
 */
public interface OcEngineApiInstruction {
}
