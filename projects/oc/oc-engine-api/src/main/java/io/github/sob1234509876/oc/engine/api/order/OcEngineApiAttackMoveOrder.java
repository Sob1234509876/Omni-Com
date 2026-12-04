package io.github.sob1234509876.oc.engine.api.order;

/**
 * Move to the destination and fight on the way: while an enemy stands inside weapon range the path
 * advance pauses for that tick and the combat side takes over (the turrets keep firing on their
 * own); once the enemy dies or is lost the walk resumes. Adds no fields to {@link OcEngineApiMoveOrder}
 * — the whole difference is that combat intercepts the march.
 */
public interface OcEngineApiAttackMoveOrder extends OcEngineApiMoveOrder {

}
