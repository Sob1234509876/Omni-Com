package io.github.sob1234509876.oc.engine.api.order;

/**
 * Pop every carried entity back into the world: offered on the <em>carrier vehicle's</em> order
 * queue. On completion each passenger is placed on the first passable tile around the vehicle;
 * passengers with no free neighbouring tile stay inside (the sweep is one pass, so the order
 * completes either way and a second debark can pick the rest up).
 */
public interface OcEngineApiDebarkOrder extends OcEngineApiOrder {

    // No payload: the passengers live in the executing vehicle's carrier components.

}
