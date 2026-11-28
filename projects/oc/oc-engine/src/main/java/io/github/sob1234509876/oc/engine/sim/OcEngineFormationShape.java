package io.github.sob1234509876.oc.engine.sim;

/**
 * The slot shapes the formation planner can lay out. Geometry is generated in a canonical frame —
 * the direction of travel is {@code +X} and the lateral axis is {@code +Y} — and then rotated into
 * the real facing, so the same shape always produces the same pattern, mirrored or turned as a whole
 * rather than reshuffled. Ported from the old {@code oc-rts-engine} {@code FormationShape}.
 */
public enum OcEngineFormationShape {

    /** Keep each unit's current offset relative to the anchor; no slots are computed. */
    NONE,

    /** One rank, front to back along the direction of travel. */
    LINE,

    /** A forward pointing wedge with the anchor at its tip. */
    WEDGE,

    /** A filled square-ish blob around the anchor. */
    BLOB,

    /** A ring with the anchor at its centre. */
    RING,

    /** Two parallel ranks side by side along the direction of travel. */
    COLUMN

}
