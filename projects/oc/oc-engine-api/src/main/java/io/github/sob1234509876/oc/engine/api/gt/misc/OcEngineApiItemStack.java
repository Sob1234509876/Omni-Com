package io.github.sob1234509876.oc.engine.api.gt.misc;

import io.github.sob1234509876.oc.collection.OccObservableValue;
import io.github.sob1234509876.oc.engine.api.ancestor.OcEngineApiInstanceAncestor;
import io.github.sob1234509876.oc.googology.api.OcGggIntegerNumber;
import lombok.NonNull;

public interface OcEngineApiItemStack extends OcEngineApiInstanceAncestor<@NonNull OcEngineApiItem> {

    /**
     * The stack's live quantity as an observable value: read it with {@code getAmount().get()}
     * and change it with {@code getAmount().set(...)}. Every real change fires the value's set
     * event, so a listener can react to quantity changes on a stack already in an inventory
     * (instead of only to the stack entering or leaving the items list). There is deliberately
     * no setter: writes must go through the observable value so the event always fires.
     */
    @NonNull
    OccObservableValue<@NonNull OcGggIntegerNumber> getAmount();

}
