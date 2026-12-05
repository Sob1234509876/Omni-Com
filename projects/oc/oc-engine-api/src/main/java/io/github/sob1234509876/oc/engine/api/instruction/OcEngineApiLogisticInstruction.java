package io.github.sob1234509876.oc.engine.api.instruction;

import io.github.sob1234509876.oc.engine.api.common.field.OcEngineApiHasFilter;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiInventoryInstance;
import io.github.sob1234509876.oc.engine.api.gt.misc.OcEngineApiItemTag;
import io.github.sob1234509876.oc.googology.api.OcGggNaturalNumber;
import lombok.NonNull;

/**
 * A standing logistics strategy: move items from a source inventory to a target
 * inventory according to the requested {@link OcEngineApiInstructionMode}.
 *
 * <p>Like the render package, the API only declares the contract and the engine
 * interprets it: every tick the engine evaluates the instruction and auto-issues
 * concrete transfer tasks. Each auto-issued task carries {@link #getName()} as its
 * issuer marker, so work the engine schedules on the instruction's behalf stays
 * traceable back to the instruction that caused it.</p>
 *
 * <p>Item eligibility follows the same white/black list style as
 * {@code OcEngineApiInventory}: both lists filter by {@code OcEngineApiItemTag}.</p>
 */
public interface OcEngineApiLogisticInstruction extends OcEngineApiInstruction,
        OcEngineApiHasFilter<OcEngineApiItemTag> {

    /**
     * Registry key of this instruction. The engine registers the instruction under
     * this name, tasks auto-issued for it carry this name as their issuer marker, and
     * removing the registry entry by this name cancels the instruction.
     */
    @NonNull
    String getName();

    /**
     * Inventory the items are taken from.
     */
    @NonNull
    OcEngineApiInventoryInstance getSource();

    /**
     * Inventory the items are delivered to.
     */
    @NonNull
    OcEngineApiInventoryInstance getTarget();

    /**
     * Target stock level for {@code KEEP_STOCKED}, total transfer quantity for
     * {@code TRANSFER}.
     */
    @NonNull
    OcGggNaturalNumber getAmount();

    /**
     * Lifecycle strategy driving how the engine evaluates this instruction each tick.
     */
    @NonNull
    OcEngineApiInstructionMode getMode();

}
